# Third-party software

RekaClient for Minecraft Java is written after RekaClient for Minecraft Bedrock, a modified version of [Flarial Client](https://github.com/flarialmc/dll-oss) (GNU AGPL-3.0). The mods, the menu and many texts and pictures come from there, and it stays under the same license: see [LICENSE](LICENSE).
It also contains the work of other people. Thank you!

## Inside the client and `RekaclientJava.exe`

| Name | Author | License |
| --- | --- | --- |
| [JSON for Modern C++](https://github.com/nlohmann/json) (launcher) | Copyright (c) 2013-2023 Niels Lohmann | [MIT](#mit-license) |
| [miniz](https://github.com/richgel999/miniz) (launcher) | Copyright 2013-2014 RAD Game Tools and Valve Software, Copyright 2010-2014 Rich Geldreich and Tenacious Software LLC | [MIT](#mit-license) |
| [stb](https://github.com/nothings/stb) (launcher) | Sean Barrett | Public domain |
| [MinGW-w64](https://www.mingw-w64.org) and the libraries of GCC (launcher) | Their authors | Their own licenses, which allow their use in any program |

| Font or picture | Author | License |
| --- | --- | --- |
| Space Grotesk | Copyright 2020 [The Space Grotesk Project Authors](https://github.com/floriankarsten/space-grotesk) | [SIL Open Font License 1.1](#sil-open-font-license-11) |
| Various icons | Flaticon ([www.flaticon.com](https://www.flaticon.com)) | See their website |

| 3D model | Author | License |
| --- | --- | --- |
| [Butterfly knife](https://sketchfab.com/3d-models/butterfly-knife-b25e6886da224169b733edcb9aae1600) (modified) | [小明一米七 (2251387929a)](https://sketchfab.com/2251387929a) | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) |
| [Karambit](https://sketchfab.com/3d-models/karambit-b3d7b23c4b834c3891030085ae3d001c) (modified) | [abbyrobb1417](https://sketchfab.com/abbyrobb1417) | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) |
| [M9 - army bayonet knife](https://sketchfab.com/3d-models/m9-army-bayonet-knife-b1d4e3823eb247a19dad7da85cece1f2) (modified) | [Maxim Lukyanov (Kakobychno)](https://sketchfab.com/Kakobychno) | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) |

What we changed in the knives: fewer triangles, a new texture with the shadows and the reflections painted in it, our own colors instead of theirs, no brand on the blade. The animations are ours, and nothing comes from the games of Valve. These three models stay under their own license, not under the one of Rekaclient.

The other models and pictures of the cosmetics are drawn by the code of the Bedrock version. One file there is not ours: `VanillaPlayer.cpp`, which the launcher uses, contains the definition of the player from [bedrock-samples](https://github.com/Mojang/bedrock-samples), (c) Mojang AB, which Mojang publishes for the people who make packs. It stays subject to the [Minecraft EULA](https://www.minecraft.net/eula), not to the license of Rekaclient.

## Not inside

- [Fabric Loader](https://fabricmc.net), Apache License 2.0, starts the client. The installation downloads it from its own site.
- [Names of Minecraft 1.8.9](https://github.com/Legacy-Fabric/yarn), by Legacy Fabric and FabricMC, [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/): only to compile.
- The Bedrock version uses more software, which is not here: see [its own list](https://github.com/1337133713377/RekaClient/blob/main/THIRD_PARTY.md).

## License texts

### MIT License

Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated documentation files (the "Software"), to deal in the Software without restriction, including without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.

### SIL Open Font License 1.1

```text
Copyright 2020 The Space Grotesk Project Authors (https://github.com/floriankarsten/space-grotesk)

This Font Software is licensed under the SIL Open Font License, Version 1.1.

-----------------------------------------------------------
SIL OPEN FONT LICENSE Version 1.1 - 26 February 2007
-----------------------------------------------------------

PREAMBLE
The goals of the Open Font License (OFL) are to stimulate worldwide
development of collaborative font projects, to support the font creation
efforts of academic and linguistic communities, and to provide a free and
open framework in which fonts may be shared and improved in partnership
with others.

The OFL allows the licensed fonts to be used, studied, modified and
redistributed freely as long as they are not sold by themselves. The
fonts, including any derivative works, can be bundled, embedded, 
redistributed and/or sold with any software provided that any reserved
names are not used by derivative works. The fonts and derivatives,
however, cannot be released under any other type of license. The
requirement for fonts to remain under this license does not apply
to any document created using the fonts or their derivatives.

DEFINITIONS
"Font Software" refers to the set of files released by the Copyright
Holder(s) under this license and clearly marked as such. This may
include source files, build scripts and documentation.

"Reserved Font Name" refers to any names specified as such after the
copyright statement(s).

"Original Version" refers to the collection of Font Software components as
distributed by the Copyright Holder(s).

"Modified Version" refers to any derivative made by adding to, deleting,
or substituting -- in part or in whole -- any of the components of the
Original Version, by changing formats or by porting the Font Software to a
new environment.

"Author" refers to any designer, engineer, programmer, technical
writer or other person who contributed to the Font Software.

PERMISSION & CONDITIONS
Permission is hereby granted, free of charge, to any person obtaining
a copy of the Font Software, to use, study, copy, merge, embed, modify,
redistribute, and sell modified and unmodified copies of the Font
Software, subject to the following conditions:

1) Neither the Font Software nor any of its individual components,
in Original or Modified Versions, may be sold by itself.

2) Original or Modified Versions of the Font Software may be bundled,
redistributed and/or sold with any software, provided that each copy
contains the above copyright notice and this license. These can be
included either as stand-alone text files, human-readable headers or
in the appropriate machine-readable metadata fields within text or
binary files as long as those fields can be easily viewed by the user.

3) No Modified Version of the Font Software may use the Reserved Font
Name(s) unless explicit written permission is granted by the corresponding
Copyright Holder. This restriction only applies to the primary font name as
presented to the users.

4) The name(s) of the Copyright Holder(s) or the Author(s) of the Font
Software shall not be used to promote, endorse or advertise any
Modified Version, except to acknowledge the contribution(s) of the
Copyright Holder(s) and the Author(s) or with their explicit written
permission.

5) The Font Software, modified or unmodified, in part or in whole,
must be distributed entirely under this license, and must not be
distributed under any other license. The requirement for fonts to
remain under this license does not apply to any document created
using the Font Software.

TERMINATION
This license becomes null and void if any of the above conditions are
not met.

DISCLAIMER
THE FONT SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO ANY WARRANTIES OF
MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT
OF COPYRIGHT, PATENT, TRADEMARK, OR OTHER RIGHT. IN NO EVENT SHALL THE
COPYRIGHT HOLDER BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
INCLUDING ANY GENERAL, SPECIAL, INDIRECT, INCIDENTAL, OR CONSEQUENTIAL
DAMAGES, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING
FROM, OUT OF THE USE OR INABILITY TO USE THE FONT SOFTWARE OR FROM
OTHER DEALINGS IN THE FONT SOFTWARE.
```
