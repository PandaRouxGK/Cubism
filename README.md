<p align="center"><img src="src/main/resources/assets/cubism/icon.png" width="160" alt="Cubism logo"></p>

<h1 align="center">Cubism<br>
<a href="https://www.curseforge.com/minecraft/mc-mods/cubism"><img src="https://img.shields.io/badge/CurseForge-Cubism-F16436?logo=curseforge&logoColor=white&style=flat" alt="Cubism on CurseForge"></a>
<a href="https://discord.gg/mu4cBXxt4f"><img src="https://img.shields.io/badge/Discord-Join-5865F2?logo=discord&logoColor=white&style=flat" alt="Cubism Discord server"></a>
</h1>

Cubism fait de l'Overworld une planète cubique finie dans l'espace. Chacune des six faces
est un monde Minecraft complet. Quand on passe un bord, la gravité tourne et on se tient
sur la face suivante.

## Le portage

Ce dépôt est un fork de Killian (PandaRouxGK). La branche de travail est `port/26.4`.
Elle porte Cubism de Minecraft 26.3 vers Minecraft 26.4.1 sur Fabric. Rien n'est fusionné
dans la branche par défaut (`main`).

## L'amont

- Mod d'origine : Cubism, par CoolpickB (https://github.com/CoolpickB/Cubism), MIT.
  Wiki d'origine : https://github.com/CoolpickB/Cubism/wiki
- Repris : le type de monde cube, les six faces, la gravité et la caméra au passage d'un
  bord, la génération et les structures, le ciel et la planète vus de l'orbite, la
  compatibilité Sodium, Iris et Voxy, et les options client
  (`config/cubism-client.properties`).

## Versions du parc

Minecraft 26.4.1, Fabric Loader 0.20.1, Fabric API 0.170.0+26.4.1, Sodium
mc26.4-0.9.4-fabric, Java 25, backend Vulkan, GPU Intel Arc A750. Version du mod : 0.5.0.
Ce dépôt déclare Loom 1.20.1 dans `gradle.properties`, et non 1.19.7.

## Build

```sh
./gradlew build
```

Le jar sort dans `build/libs/`. Pour copier chaque build dans une instance de test :

```properties
cubism.deployDir=/chemin/vers/instance/mods
```

dans `~/.gradle/gradle.properties`.

## Le jar

- Fichier : `build/libs/cubism-0.5.0.jar`
- Copie de test : `jars-26.4/cubism-0.5.0+mc26.4.1.jar`
- Taille : 1 122 809 octets
- SHA-256 : `e46454e949b87530c65475e43807d214dfd9e1eba03e80f82ff1b346dec9e582`

La copie de test a la même empreinte que le jar construit.

## Changements du port

- `763dd1b1` — porte le mod sur Minecraft 26.4.1 (Fabric API 0.170.0+26.4.1, 19 décembre
  2026).
- `34c6e5a7` — corrige l'injection du recul d'explosion : en 26.4 le recul du joueur part
  dans un `ClientboundAddEntityMotionPacket` et non plus dans une carte, donc l'injection
  dans `ServerExplosionMixin` échouait et le premier creeper qui explosait plantait le
  serveur.
- `97b01d0` — porte le mod sur Minecraft 26.4.
- `4387aec` — fixe le repère du ciel dans l'extracteur de niveau, sinon le soleil, la lune
  et les étoiles n'avaient pas de repère et la planète restait cachée.
- `bae95c8` — garde un monde cube hors des réglages expérimentaux : un monde déjà sauvegardé
  se rouvre sans passer par l'écran d'avertissement.
- `339d3da` — lit le bloc au travers d'une couture sans mourir sur une palette en
  reconstruction (l'erreur `MissingPaletteEntry`).
- `3c3eafd` — dessine les niveaux de détail de Voxy une fois par face, avec l'indice de face.
- `c433c1c` — attend en tête du parcours d'arbre et spécifie le masquage de faces Vulkan.
- `e8c97d3` — suit le bound store et les shaders Vulkan de Voxy.
- `51e23ba` — suit Sodium 0.9 et Iris 1.12 dans la compatibilité de rendu.
- `2f02f43` — décrit les limites 26.4 et les coordonnées cube des commandes.
- `6df4428` — atteint le flux d'upload de Voxy par réflexion.

## Tests fonctionnels 26.4.1

- Traversée d'arête à pied, en sprint et en saut, avec bascule de gravité sur la face
  EST : OK.
- Génération de chunks sur les faces SUD et EST : aucun trou.
- Minage et pose près d'une arête : cohérents.
- Explosion TNT près de la couture : OK après la correction de `34c6e5a7`. Avant, le
  serveur plantait avec `InjectionError` sur `ServerExplosionMixin`.

Incertain : le Nether, l'End, les structures et les autres entités ne sont pas testés.
Voxy, Sodium et Iris ne sont pas testés sur 26.4.1. Rien de Cubism ne dépend de Voxy.

Session 26.4, captures dans `26.4Fabric/captures/cubism/` (`A1`–`A3`, `B1`–`B3`,
`P1`–`P3`, `face-off-260.png`, `opengl_world.png`) :

- Le mod charge dans `cubism-test`, un monde cube s'ouvre et se rouvre, et le journal ne
  montre aucune exception Cubism.
- Sodium et Voxy chargent avec Cubism ; le rendu des faces passe par Sodium 0.9.
- Un avertissement reste au démarrage :
  `Cubism could not patch the Voxy shader post/blit_texture_depth_cutout.frag: the faces
  of the cube will overlap`.
- La lumière du terrain près d'un bord prend la lumière de la face de la caméra, sans
  mélange vers la face suivante. Les entités, blocs-entités et particules gardent leur
  propre lightmap.
- Les packs de shaders testés : Complementary Reimagined r5.10.1 et BSL 10.1.9 rendent le
  monde et passent un bord.

## Ce qui reste ouvert

- Le mélange de lumière du terrain au bord est perdu : 26.4 garde la lightmap dans deux
  octets. Le TODO est dans `sample_lightmap.glsl`.
- Le patch du shader de Voxy échoue (`blit_texture_depth_cutout.frag`), donc les faces de
  la planète peuvent se recouvrir avec Voxy.
- Voxy, Sodium et Iris ne sont pas testés sur 26.4.1 ; rien de Cubism ne dépend de Voxy.
- Le Nether, l'End, les structures et les autres entités ne sont pas testés en 26.4.1.
- Les nuages n'ont plus de passe OIT séparée en 26.4 ; le garde qui copiait la profondeur
  une fois est retiré.
- Les commandes visent le cube, pas le stockage : `/setblock 700 80 0` sort de la face.
  Utiliser `execute at @p run setblock ~ ~5 ~ stone`.

## Rappel

Rien n'est fusionné dans la branche par défaut. Ce fork vit sur `port/26.4`.

## License

MIT. See [LICENSE](LICENSE).
