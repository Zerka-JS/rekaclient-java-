# RekaClient pour Minecraft Java

Les cosmétiques, les couteaux et les mods de [RekaClient](https://github.com/1337133713377/RekaClient), pour Minecraft Java **26.4.1** et **1.8.9**. La 26.4.1 est **en maintenance** : le lanceur la montre, mais seule la 1.8.9 peut être choisie pour le moment.

> Ce n'est pas un produit officiel de Minecraft. Mojang et Microsoft ne l'ont pas approuvé et n'y sont pas associés.
> RekaClient est une version modifiée de [Flarial Client](https://github.com/flarialmc/dll-oss). L'équipe de Flarial ne s'en occupe pas : ne lui signale pas les problèmes d'ici.

![Le lanceur](docs/launcher.png)

## Installer

1. Télécharge `RekaclientJava.exe` et mets-le où tu veux, par exemple sur le bureau. Il n'y a rien d'autre à installer.
2. Ouvre-le, choisis ta version de Minecraft et tes cosmétiques, puis clique sur **Jouer**.
3. Le jeu s'ouvre tout seul, avec la bonne version. Si le launcher de Minecraft était déjà ouvert, Rekaclient le ferme d'abord, sinon il ne verrait pas la nouvelle version.

Rekaclient ouvre le launcher de Minecraft sans le montrer et clique sur son bouton pour toi. Il ne le montre que s'il a besoin de toi, par exemple pour accepter un avertissement la première fois.

C'est lui qui connaît ton compte : Rekaclient ne te demande jamais ton mot de passe. Il faut donc l'avoir ouvert au moins une fois, avec un compte qui possède Minecraft Java.

Windows peut dire qu'il ne connaît pas l'éditeur, car le programme n'est pas signé : « Informations complémentaires », puis « Exécuter quand même ».

Tes mondes, tes serveurs et tes réglages restent les mêmes. Ce que tu changes dans le lanceur arrive tout de suite dans le jeu, et l'inverse aussi. Pour ajouter d'autres mods Fabric, mets-les dans `.minecraft/rekaclient/26.4.1/mods` ou `.minecraft/rekaclient/1.8.9/mods`. OptiFine et les mods Forge ne marchent pas avec.

**Sur Mac et Linux**, il n'y a pas le lanceur : ferme le launcher de Minecraft, double-clique sur `rekaclient-mc26.4.1-….jar` ou `rekaclient-mc1.8.9-….jar` et accepte. Les cosmétiques se choisissent dans le menu du jeu. Il faut Java pour ouvrir ce fichier.

## Dans le jeu

- **K** ouvre le menu, comme dans la version Bedrock : réglages, cosmétiques, mods, place des mods et configs (plusieurs ensembles de réglages). Il est en français ou en anglais. Le bouton **R** du menu principal et du menu pause ouvre les cosmétiques.
- Le mod **Purple Night** rend le jeu plus sombre, avec un ciel violet foncé et des couteaux tout blancs qui brillent. La couleur, la force du halo et l'obscurité se règlent.
- Le mod **Animations Reka** est allumé dès le départ : la lame laisse une traînée quand tu frappes, ceux que tu élimines partent en cubes de lumière, le logo s’assemble à l’ouverture du menu, et les touches et les messages bougent. Chaque animation se coupe à part.
- Dans ce menu, « Placer les mods » (le crayon) déplace à la souris ce qui est affiché à l'écran. Tu peux lui donner une touche dans les réglages.
- Les couteaux remplacent les épées. Accroupis-toi pour inspecter le couteau, ou choisis une touche dans le lanceur : chaque couteau a quatre ou cinq inspections, jouées l'une après l'autre.
- Toi seul vois tes cosmétiques.
- Certains serveurs interdisent des mods comme CPS Limiter ou Null Movement : vérifie leurs règles.

## Compiler

GitHub compile chaque changement : les fichiers sont en bas de chaque page de l'onglet **Actions**. Chez toi, il faut Java 25 et Gradle 9.8 :

```sh
gradle build   # versions/26.4.1/build/libs et versions/1.8.9/build/libs
```

Le lanceur contient ces fichiers, il se compile donc après. Sur Linux, avec CMake et MinGW (`g++-mingw-w64-x86-64-posix`) :

```sh
cmake -S launcher -B launcher/build --toolchain mingw.cmake
cmake --build launcher/build    # launcher/build/RekaclientJava.exe
```

Il reprend l'interface et les cosmétiques de la version Bedrock, que CMake télécharge depuis [son dépôt](https://github.com/1337133713377/RekaClient). Pour qu'il propose une mise à jour aux joueurs : change `version` dans `gradle.properties` et dans `launcher/CMakeLists.txt`, pousse, puis **Actions** → **Build** → **Run workflow** en cochant la case. GitHub publie alors la *release* que le lanceur cherche.

### Lancer le jeu sans le launcher de Minecraft

Le lanceur sait le faire : il connecte le compte Microsoft du joueur dans son navigateur, télécharge les fichiers du jeu chez Mojang, puis démarre le jeu. Mojang doit d'abord autoriser chaque lanceur, donc cette partie dort tant qu'il n'a pas de numéro d'application :

1. Sur https://entra.microsoft.com, inscrire une application pour les « comptes Microsoft personnels uniquement », avec l'adresse de redirection `http://localhost` (client public, mobile et bureau).
2. Demander l'autorisation de Mojang avec le formulaire https://aka.ms/mce-reviewappid.
3. Une fois l'autorisation reçue, écrire l'« ID d'application (client) » dans `CLIENT_MICROSOFT_ID`, dans `launcher/CMakeLists.txt`. Ce n'est pas un secret.

Sans numéro, ou si Mojang refuse la connexion, le lanceur passe par le launcher de Minecraft, qui reste caché. `launcher/test` le vérifie sur un vrai Windows à chaque envoi.

`gradle :versions:26.4.1:runClientGameTest` joue tout seul au vrai jeu et prend des images dans `versions/26.4.1/build/run/gametest/screenshots`. `gradle :versions:1.8.9:runGametest` fait pareil pour la 1.8.9, sur Linux, avec `xdotool` et Java 8 (`-Prekaclient.java8=/chemin/bin/java`).

La 1.8.9 n'a pas de noms officiels ni de Fabric officiel : ceux de `versions/1.8.9/mappings` viennent de [Legacy Fabric](https://github.com/Legacy-Fabric/yarn), et le jeu démarre avec le chargeur habituel de Fabric.

## Licence

[GNU AGPL 3.0](LICENSE), comme Flarial Client : tu peux utiliser, modifier et partager ce programme, à condition de donner aussi son code source sous la même licence. Il est fourni sans aucune garantie.

Merci à toutes les personnes qui ont créé [Flarial Client](https://github.com/flarialmc/dll-oss), et aux auteurs des [logiciels, polices et icônes utilisés](THIRD_PARTY.md).
