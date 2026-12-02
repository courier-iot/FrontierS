FRONTIER S - CUSTOM SPRITE SHEETS
=================================
Put PNG files in this folder (app/src/main/assets/sprites/) and rebuild.
Any PNG found here replaces the code-drawn pixel art for that thing.
Anything without a PNG keeps using the built-in art, so you can replace art one piece at a time.

Draw at 1x pixel size with transparent backgrounds. The game scales them up with crisp
(nearest-neighbour) scaling. Frames sit side by side in one row, all the same width.
Sprites are drawn facing RIGHT and are flipped automatically when facing left.

HEROES
  hero_vanguard.png, hero_gunslinger.png, hero_voidmage.png
    4 frames: idle | walk 1 | walk 2 | climb (back view)
    Suggested frame size: 24 x 32
    (hero.png is used for any class that has no class-specific sheet)

MONSTERS  (2 frames: step A | step B)
  rock_mite.png, glow_slug.png, dune_skitter.png, sand_bat.png,
  crystal_crawler.png, shard_bat.png, cap_slug.png, gem_lizard.png,
  spore_shambler.png, fang_lizard.png, thorn_bat.png, vine_crawler.png,
  hive_drone.png, hive_warrior.png, hive_spitter.png, royal_guard.png,
  hive_queen.png
    Suggested frame size: about 30 x 18 (the Queen about 42 x 32)

GATHERING NODES  (1 frame)
  copper_vein.png, iron_vein.png, prism_node.png, void_vein.png,
  moss_patch.png, spore_node.png, starbloom_node.png
    Suggested size: 26 x 18

ITEM ICONS  (1 frame, about 14 x 14)
  item_<item id>.png   e.g. item_copper_ore.png, item_iron_vanguard.png, item_med_gel.png
