# RekaClient pour Minecraft Java

Les cosmétiques, les couteaux et les mods de [RekaClient](https://github.com/1337133713377/RekaClient), pour Minecraft Java **26.4.1**.

> Ce n'est pas un produit officiel de Minecraft. Mojang et Microsoft ne l'ont pas approuvé et n'y sont pas associés.
> RekaClient est une version modifiée de [Flarial Client](https://github.com/flarialmc/dll-oss). L'équipe de Flarial ne s'en occupe pas : ne lui signale pas les problèmes d'ici.

## Installer

1. Ouvre au moins une fois le launcher de Minecraft, puis ferme-le.
2. Double-clique sur `rekaclient-mc26.4.1.jar` et accepte.
3. Rouvre le launcher, choisis **RekaClient 26.4.1** à côté du bouton Jouer, puis joue.

Tes mondes, tes serveurs et tes réglages restent les mêmes. Pour ajouter d'autres mods Fabric, mets-les dans `.minecraft/rekaclient/26.4.1/mods`.

**Le double-clic ne fait rien ?** Il faut Java sur ton PC pour ouvrir ce fichier. Sinon, installe [Fabric](https://fabricmc.net/use/installer/) pour la 26.4.1 et mets le fichier dans le dossier `mods` de Minecraft. Fabric API n'est pas nécessaire.

## Dans le jeu

- **K** ouvre le menu : mods, cosmétiques et réglages. Le bouton **R** du menu principal et du menu pause ouvre les cosmétiques.
- Dans ce menu, « Move the HUD » déplace à la souris ce qui est affiché à l'écran. Tu peux lui donner une touche dans les réglages.
- Les couteaux remplacent les épées. Accroupis-toi pour inspecter le couteau.
- Toi seul vois tes cosmétiques.
- Certains serveurs interdisent des mods comme CPS Limiter ou Null Movement : vérifie leurs règles.

## Compiler

GitHub compile chaque changement : le fichier est en bas de chaque page de l'onglet **Actions**. Chez toi, il faut Java 25 et Gradle 9.8 : `gradle :versions:26.4.1:build`. Le résultat est dans `versions/26.4.1/build/libs`.

`gradle :versions:26.4.1:runClientGameTest` joue tout seul au vrai jeu et prend des images dans `versions/26.4.1/build/run/gametest/screenshots`.

## Licence

[GNU AGPL 3.0](LICENSE), et le [travail d'autres personnes](THIRD_PARTY.md).
