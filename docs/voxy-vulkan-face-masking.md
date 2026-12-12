# Masquage par face dans le cœur Vulkan de Voxy

Note pour le dépôt Voxy. Cubism masque les faces de la planète cube pour Voxy sur OpenGL.
Sur Vulkan, ce masquage est inactif. Ce document dit ce que le cœur Vulkan doit exposer.

## Le problème

Sur OpenGL, Cubism dessine Voxy une fois par face, avec un depth par face. Chaque passe marque
dans le stencil où se trouve le terrain de sa face, donc Voxy ne dessine pas les faces cachées.

Sur Vulkan, `VoxyRenderSystem.renderOpaque` retourne au début quand `vkCore != null`, et
`VkRenderCore` dessine toute la scène en une passe. Cubism ne peut pas s'y brancher.

## Ce que Cubism ne peut pas faire

Le pipeline `setup_stencil_depth` est créé par `VkCompositor.ensureSetupPipeline` avec
`bindings = List.of(sampler(0))` et `pushConstantBytes = 8`. Cubism ne crée pas ce pipeline.
Il ne peut donc pas ajouter de descripteurs ni agrandir le bloc de push constants.

## Ce que le fork doit exposer

1. **Deux bindings de depth dans le pipeline de setup** : `binding = 1` et `binding = 2`,
   de type texture 2D, format du depth. Cubism y lie le depth du terrain de la face précédente.
2. **Un index de face dans les push constants** : un entier, par exemple `uint faceIndex`.
   Le bloc passe de 8 à 12 octets. `0` veut dire « pas de masquage » (comportement actuel).
3. **La boucle sur les faces dans `VkRenderCore`** : une passe de setup et de rendu opaque par
   face active, avec un depth et un stencil propres à la face. La première face construit la
   géométrie, les suivantes réutilisent ses listes de tirage.

## Le shader

Dans `post/setup_stencil_depth.frag`, si `faceIndex > 0`, marquer le stencil seulement là où
le depth de la face passée cache celui de la face courante. L'uniforme doit être dans le bloc
de push constants, pas en variable globale : SPIR-V refuse une variable globale de ce genre.

## Ce qu'il faut livrer

- Les bindings et le push constant dans `VkCompositor.ensureSetupPipeline`.
- La boucle par face dans `VkRenderCore`, avec un point d'entrée que Cubism peut appeler.
- Un accès public aux textures de depth par face, pour que Cubism les lie.

Avec ces trois points, Cubism peut porter ses patches de shader sans changer le fork.

## État dans Cubism (13 décembre 2026)

Le masquage est branché : `VoxyVulkanFace` appelle `renderFrame(..., face + 1)` par réflexion depuis
`VoxyTerrainRendering.renderOpaque`. `-Dcubism.voxyFaceMask=false` revient à la passe unique.

La preuve est le compteur du fork, pas une image :
- avec le branchement : 147 575 à 409 920 fragments rejetés par passe, 292 546 dans une session ;
- sans : aucune ligne `fragments rejected by the mask`.

L'image ne peut pas montrer la différence : le masque ne rejette un pixel que là où le terrain vanilla
d'une face déjà dessinée est plus proche. Il faut donc la caméra à moins de 192 blocs d'une arête, le
regard le long de l'arête, et le terrain de la face proche devant les niveaux de détail de la face arrière.
Une caméra en spectateur au-dessus du centre d'une face ne remplit jamais ces trois conditions.
