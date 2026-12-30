# Exporting the cosmetics

The cosmetics are written once, in C++, in [RekaClient](https://github.com/1337133713377/RekaClient) (folder `cosmetics`).
This tool runs that code and saves the result, so the Java version always shows exactly the same models, colors and movements.

```sh
./export.sh <folder of the RekaClient repository>
```

It needs `g++` (C++23) and Python. It writes:

- `core/src/main/resources/assets/rekaclient/cosmetics`: the models and their names (English and French);
- `core/src/main/resources/assets/rekaclient/knives`: the three 3D knives, copied as they are;
- `core/src/main/resources/assets/rekaclient/textures/title`: the pictures of the title screen;
- `core/src/test/resources/golden`: what the C++ code computes, for the tests of the Java code.

Last export: RekaClient 1.9.0, commit `cdfc6f3f55cb6f44ae7bd2a23679ea1f11d65932`.
