// Writes the cosmetics of the Bedrock version as files for the Java one. See README.md in this folder.
// The numbers are big-endian, as java.io.DataInputStream reads them. Each file is compressed with zlib.
#include <algorithm>
#include <bit>
#include <filesystem>
#include <fstream>
#include <iostream>
#include <map>

#include <miniz/miniz.h>

#include "ArmMoves.hpp"
#include "Catalog.hpp"
#include "Knives.hpp"
#include "Mannequin.hpp"
#include "Preview.hpp"
#include "Scenery.hpp"
#include "Worn.hpp"

using namespace Cosmetics;
namespace fs = std::filesystem;

namespace {
    class Writer {
    public:
        void u8(const int value) { bytes.push_back(static_cast<unsigned char>(value)); }
        void u16(const int value) { u8(value >> 8 & 0xff), u8(value & 0xff); }
        void u32(const uint32_t value) { u16(static_cast<int>(value >> 16)), u16(static_cast<int>(value & 0xffff)); }
        void f32(const float value) { u32(std::bit_cast<uint32_t>(value)); }
        void vec(const Vec3& v) { f32(v.x), f32(v.y), f32(v.z); }
        void text(const std::string& value) { u16(static_cast<int>(value.size())); for (const char c : value) u8(c); }
        void matrix(const Matrix& matrix) { for (const float value : matrix.m) f32(value); }
        void image(const Image& image) {
            u16(image.width), u16(image.height);
            for (const Rgba& p : image.pixels) u8(p.r), u8(p.g), u8(p.b), u8(p.a);
        }
        void save(const fs::path& file) const {
            fs::create_directories(file.parent_path());
            mz_ulong size = mz_compressBound(static_cast<mz_ulong>(bytes.size()));
            std::vector<unsigned char> packed(size);
            if (mz_compress2(packed.data(), &size, bytes.data(), static_cast<mz_ulong>(bytes.size()), 9) != MZ_OK) throw std::runtime_error("Cannot compress " + file.string());
            std::ofstream(file, std::ios::binary).write(reinterpret_cast<const char*>(packed.data()), static_cast<std::streamsize>(size));
        }

    private:
        std::vector<unsigned char> bytes;
    };

    void write(const fs::path& file, const std::string& content) {
        fs::create_directories(file.parent_path());
        std::ofstream(file, std::ios::binary).write(content.data(), static_cast<std::streamsize>(content.size()));
    }

    void writeWave(Writer& out, const Wave& wave) {
        for (const float value : {wave.base, wave.amplitude, wave.speed, wave.phase, wave.rate, wave.period, wave.offset}) out.f32(value);
    }

    void writeModel(const Model& model, const fs::path& file) {
        Writer out;
        out.u8(model.glows);
        out.f32(model.liveliness);
        out.image(model.texture);
        out.u16(static_cast<int>(model.bones.size()));
        std::map<std::string, int> numbers;
        for (const Bone& bone : model.bones) {
            const int number = static_cast<int>(numbers.size());
            numbers[bone.name] = number;
            out.text(bone.name);
            out.u8(bone.parent.empty() ? 255 : numbers.at(bone.parent)); // The parents come first
            out.vec(bone.pivot), out.vec(bone.rotation);
            out.u8(bone.staysLevel);
            const bool moves = std::ranges::any_of(bone.turn, [](const Wave& w) { return !w.isZero(); }) || std::ranges::any_of(bone.move, [](const Wave& w) { return !w.isZero(); });
            out.u8(moves);
            if (moves) {
                for (const Wave& wave : bone.turn) writeWave(out, wave);
                for (const Wave& wave : bone.move) writeWave(out, wave);
            }
            out.u16(static_cast<int>(bone.cubes.size()));
            for (const Cube& cube : bone.cubes) {
                out.vec(cube.origin), out.vec(cube.size), out.vec(cube.pivot), out.vec(cube.rotation);
                for (const FaceUv& face : cube.faces) out.f32(face.u), out.f32(face.v), out.f32(face.width), out.f32(face.height);
            }
            if (!bone.mesh.triangles.empty()) throw std::runtime_error("Only the knives have triangles");
        }
        out.save(file);
    }

    /// What the Java code must find too: see KnifeGoldenTest and PreviewGoldenTest.
    void writeGolden(const fs::path& folder) {
        Writer poses;
        const auto pose = [&](const Pose& p) { for (const auto& joint : p.values) for (const float value : joint) poses.f32(value); };
        for (const Item& knife : knives()) {
            const KnifeMoves& moves = movesOf(knife.id);
            const float whole = moves.takeOut.length + moves.inspect.length + 2 * 0.4f + 4 * 0.5f;
            for (int i = 0; i < 200; i++) {
                const Pose p = demonstration(moves, whole * static_cast<float>(i) / 200);
                pose(p);
                poses.matrix(knifeOnScreen(knife, p.screen(), 100));
            }
            poses.matrix(knifeInHand(knife, 100));
            poses.matrix(knifeInHand(knife, 160)), poses.matrix(knifeOnScreen(knife, demonstration(moves, 0.3f).screen(), 160));
            for (const int fov : {50, 70, 90, 100}) {
                const ArmMoves& arm = armMovesOf(knife.id, fov);
                const float all = arm.takeOut.length + arm.inspect.length + 2 * 0.4f + 4 * 0.5f;
                for (int i = 0; i < 300; i++) {
                    const ArmPose p = armDemonstration(arm, all * static_cast<float>(i) / 300);
                    const Matrix right = armOnScreen(true, p.right);
                    poses.matrix(right), poses.matrix(armOnScreen(false, p.left)), poses.matrix(right * knifeInFist(arm.grip));
                    pose(p.knife);
                }
            }
        }
        poses.save(folder / "poses.bin");

        // One pixel out of 53 of each texture
        Writer paint;
        for (const Item& knife : knives()) {
            for (int finish = -1; finish < static_cast<int>(finishes().size()); finish++) {
                const Model model = buildKnife(knife, finish < 0 ? nullptr : &finishes()[static_cast<size_t>(finish)], tiers()[static_cast<size_t>(finish + 1) % tiers().size()]);
                for (size_t i = 0; i < model.texture.pixels.size(); i += 53) {
                    const Rgba p = model.texture.pixels[i];
                    paint.u8(p.r), paint.u8(p.g), paint.u8(p.b), paint.u8(p.a);
                }
            }
        }
        paint.save(folder / "paint.bin");

        Writer pictures;
        Selection selection;
        std::mt19937 generator(7);
        for (int i = 0; i < 3; i++) {
            selection.chooseRandomly(generator);
            for (const SlotInfo& slot : allSlots()) {
                const Item* item = selection.get(static_cast<Slot>(&slot - allSlots().data()));
                pictures.text(item ? item->id : "");
            }
            pictures.image(Preview::player(selection, 200, 260, 25, 0.4f));
            pictures.image(Preview::firstPerson(selection, 240, 160, 2.6f));
        }
        for (const Item& knife : knives()) pictures.image(knifeIcon(knife, &finishes()[0], tiers()[3]));
        pictures.save(folder / "pictures.bin");
    }
}

int main(const int count, char** arguments) {
    if (count != 4) {
        std::cerr << "Usage: export <folder of the .knife files> <resources of the core> <resources of its tests>\n";
        return 1;
    }
    const fs::path knifeFolder = arguments[1], folder = fs::path(arguments[2]) / "assets/rekaclient";
    std::string catalog = "# Made by tools/export-cosmetics. slot, or item: id, English name, French name\n";
    size_t models = 0;
    for (const SlotInfo& slot : allSlots()) {
        catalog += std::string("slot\t") + slot.id + "\t" + slot.name.english + "\t" + slot.name.french + "\n";
        for (const Item& item : slot.items) {
            catalog += std::string("item\t") + item.id + "\t" + item.name.english + "\t" + item.name.french + "\n";
            if (item.build == nullptr) continue;
            writeModel(item.build(), folder / "cosmetics" / slot.id / (std::string(item.id) + ".bin"));
            models++;
        }
    }
    write(folder / "cosmetics/catalog.tsv", catalog);
    for (const Item& knife : knives()) fs::create_directories(folder / "knives"), fs::copy_file(knifeFolder / (std::string(knife.id) + ".knife"), folder / "knives" / (std::string(knife.id) + ".knife"), fs::copy_options::overwrite_existing);
    writeModel(mannequin(), folder / "cosmetics/mannequin.bin");
    writeModel(mannequinArm(true), folder / "cosmetics/arm_right.bin");
    writeModel(mannequinArm(false), folder / "cosmetics/arm_left.bin");
    write(folder / "textures/title/title.png", title().png());
    const auto sides = panorama();
    for (size_t side = 0; side < sides.size(); side++) write(folder / ("textures/title/panorama_" + std::to_string(side) + ".png"), sides[side].png());
    writeGolden(arguments[3]);
    std::cout << models << " models, " << knives().size() << " knives, " << finishes().size() << " finishes\n";
}
