# Scriptorium 1.0.0 Release

Scriptorium is a storage mod for Minecraft 1.21.1 with NeoForge 21.1.249 or later in the 21.1 series. Enchanted volumes keep their contents on the shelf. An Appendix Lectern can also catalogue items and fluids in external containers.

![Catalogue Lectern and a full Archive Shelf in the Minecraft renderer](guide/archive-furniture.png)

## Install

Place `scriptorium-1.21.1-1.0.0.jar` in the instance’s `mods` folder, replacing the earlier Scriptorium JAR. For multiplayer, install the same JAR on the server and each client. Scriptorium runs with NeoForge alone.


The [playtest checklist](TEST-CHECKLIST.md) gives the steps and expected results for this update.

## In-game Field Guide

Craft your first Gnosis Press at a crafting table or an upgraded Catalogue Lectern to receive the *Scriptorium Field Guide*. Each player earns one copy. With a full inventory the book drops at the crafter’s feet, reserved for them. If you already own a Press or lose the guide, use a plain book on a placed Press to bind a replacement.

Open the signed book and select a chapter. Its 70 pages cover your first library, volumes and atlases, crafting orders, familiars, enchantments and XP, remote libraries and travel, everyday tools, and large builds. Use **Topics** to return to the current chapter or **Chapters** to return to the contents.

![The in-game contents and the instructions for filing your first stack, at GUI scale 3](guide/field-guide.png)

## Server tick performance

The Library Interface now shares its sorted item list across machine reads. Shelf changes notify the libraries using that shelf. Pending orders reuse their network lookup and recheck permissions before each operation. Bookworms count reserved stock once per pickup attempt. Ordinary shelves skip research scans, and formed Armillaries skip empty sky sections.

The [dedicated-server benchmark](guide/performance/README.md) compares the 1.18.0 and 1.18.1 development builds used to measure the optimizations included in this release and includes the measurements and test fixture.

## Chapters 17 and 18

### Chapter 17 · Scholar’s Comfort

Connect the Deposit Lectern, Library Register and Library Bell to a shelf network by adjacency or with the Bookmarker. The Charter controls who may view the network, file stock and configure it.

| Item or workstation | How to use it |
| --- | --- |
| Deposit Lectern | Use with an empty hand to file everything that fits from unlocked inventory slots. Sneak-use to toggle individual slots. The nine hotbar slots start locked. Armor and the offhand stay equipped. |
| Courier Satchel | Use the satchel on a Catalogue Lectern or Deposit Lectern to pair it. Carry it within 32 blocks in the same dimension to file newly picked-up resources from unlocked slots. Use it in the air to pause or resume. |
| Favourite Bookmark | Hold an example in your other hand and use the bookmark to pin or unpin that exact item. Your favourites appear first in your lectern results. Use it on a network block with the other hand empty to see your pins. |
| Library Register | Use with an empty hand. Read mounted volume and bay counts, ordinary item usage and capacity, resource totals, and conservation rules. The pages also open the Chronicle and your pins. |
| Volume Locator | Hold the item or book you want in your other hand and use the locator on the library. It reports the first matching shelf’s dimension and coordinates and marks up to 16 matching shelves in your dimension with particles. |
| Transcription Seal | Sneak-use on a configurable device to copy its settings, then use on another of the same type to apply them. Supported devices include Requesters, Library Interfaces, Sentinels, Words lecterns and Illuminated Indexes. |
| Architect’s Index | Use on opposite corners of a build, up to 32 blocks per side. Use the index in the air for its material list or on a Library Register to compare each quantity against filed stock. Sneak-use to start a new measurement. |
| Chronicle of Transactions | Place a Library Register to start recording. Use the Chronicle on a library component to read the nearest register’s last 96 entries. The ledger records filing, withdrawals, orders and craft consumption with item, amount, day and actor. |
| Conservation Seal | Hold a sample stack in your other hand and use the seal on a Library Register. The stack count sets the quantity reserved for manual use. Sneak-use with a matching sample to remove the rule. Each register holds up to 64 rules. |
| Recovery Volume | Mount the book on a connected shelf. It holds up to nine stacks of stranded materials from interrupted work, including their names, durability and enchantments. Take the book off the shelf and use it to reclaim one stack at a time. |
| Library Bell | Ring it with an empty hand to recall your assigned Book Keepers and Bookworms within 48 blocks. Keepers return to a linked station. A courier delivering cargo returns to its destination. |

![Library Register with occupied bays and stored stock](guide/register-1180.png)

### Chapter 18 · Universal Archive

The **Lost Library Tree** generates in new eligible Overworld chunks. A doorway between the roots leads to a small reading room with two stocked Archive Shelves. Some of its removable volumes already contain items. Iron ingots are the most common reward. Each filled-volume loot roll has a 2% chance to hold a diamond. A hostile Lost Book Keeper and Lost Bookworm guard the room. Their red eyes distinguish them from the familiars you keep at home.

The tree uses the wood that grows most frequently in its biome. Equally common families share a seeded random choice. Bark, foliage and planks follow the chosen timber, including Archwood when it is dominant. A biome without a tree source uses dark oak. With commands enabled, use `/locate structure scriptorium:lost_library_tree`.

![A naturally generated Lost Library Tree](guide/lost-library-tree.png)

![The reading room inside the trunk](guide/lost-library-room.png)

### Inventory art and catalogue joinery

The inventory set includes 146 items for the base installation and 48 more when the supported integrations are present. Metal pieces have brighter cut edges, volumes have distinct binding marks, and Gnosis is a pressed brass sheet with an XP-green edge and a live enchantment glint. Familiar bindings still show the miniature creature in your hand. The Book Shield retains its first-person shield pose.

![Scriptorium inventory items as rendered by Minecraft](guide/inventory-art.png)

The boards, posts, folios and trim on the Combiner Catalogue and Grand Combiner Catalogue now meet at a single visible surface. The side panels and top stay stable when you circle a catalogue or look down at it.

![Placed Combiner Catalogue viewed from above and to the side](guide/catalogue-joinery.png)

### Integration entry points

Add-ons can call `dev.scriptorium.ScriptoriumAccess` on the server thread. Supply a loaded library position and the acting player, or pass a null player to use automation permissions. `list` returns matching samples and quantities. `deposit` returns the accepted count and leaves ownership of the input stack with the caller. `withdraw` returns the extracted stack. Both transfers accept a simulation flag. `order` queues a request for a product. A worldgen add-on with a custom tree generator can supply its configured feature ID, log, planks and leaves through `registerTreeTimber`.

## Chapters 12–16

Version 1.16.0 combined five chapters with the Sidereal Armillary and the networked Enchanter. Existing Large Armillary Spheres become controllers. Their new frames must be assembled before they generate XP. Existing Rudimentary Armillaries still burn fuel.

| Chapter | First thing to try |
| --- | --- |
| 12 · The Wandering Scholar | Fit a Chapter of Collection or Replenishment in your Compendium. |
| 13 · The Grand Scriptorium | Staff two physical desks with two Keepers, then order work from their shared pattern shelves. |
| 14 · Beyond the Pages | Bind a Lesser Spatial Atlas and relocate a small build between two clear sites. |
| 15 · Words of Creation | Pulse a Manifestation Lectern to place a block from library stock. |
| 16 · The Grand Librarian | Sign a Librarian’s Commission at a Catalogue Lectern and summon the golem nearby. |

## Chapter 12 · The Wandering Scholar

Fit a chapter in one of the Compendium’s eight sockets, then select its tab. Each recipe combines a book, a feather, one Gnosis and the ingredient listed below. For library actions, sneak-use the Compendium on a Catalogue Lectern to pair it. The lectern must be loaded, and the library charter must allow remote access and the relevant action.

| Chapter | Ingredient | How to use it |
| --- | --- | --- |
| Replenishment | Barrel | Select a hotbar slot and choose **Remember slot**. The item, its components and its current count become that slot’s target. Choose **Restock now** or turn on automatic restocking. Remember an empty slot to clear it. |
| Collection | Hopper | **Collect now** files up to 64 nearby dropped items within four blocks. Automatic collection checks once per second. Pickup delays, ownership and shelf capacity apply. |
| Return | Ender pearl | **Return home** spends one carried Gnosis in survival to land beside the paired lectern. A blocked landing leaves the Gnosis in your inventory. |
| Construction | Bricks | Turn on automatic replacement to draw matching blocks from storage after placing them from either hand. |
| Mending | Anvil | Select a damaged hotbar item and choose **Repair item**. Each XP point drawn from a library Experience Volume repairs two durability. |
| Equipment | Armor stand | Choose one of two gear sets and press **Swap set**. The chapter exchanges the four worn armor pieces and offhand item with that set. Wear, names and enchantments stay with each item. |
| Appraisal | Spyglass | Sneak-use the Compendium on a machine or container face to read its exposed slot count, item count, fluid total and energy. |
| Administration | Writable book | Open **Jobs** or **Patterns** from the chapter. Sneak-use a catalogue to select it, then use **File leaf** with a matching written leaf on the cursor or in the offhand, or **Take last leaf** to retrieve one. To assign or release a worker, sneak-use the Compendium on your Book Keeper, then on the catalogue. Sneak-use the same Keeper again to clear the selection. |
| Classification | Name tag | Use four independent tabs to organize items. **Toggle title** adds or removes a cursor or offhand sample. **Rename tab** takes the name of a renamed sample. **Browse tab** shows matching stocked items in the lectern catalogue, with search and normal transfers. Each tab holds up to 32 distinct item variants. |

Replenishment, Collection and Construction use the configured wireless item-transfer XP rate. Remembered items and Classification samples retain distinctions such as names and enchantments.

![The Compendium’s Wandering Scholar pages](guide/wandering-scholar.png)

## Chapter 13 — The Grand Scriptorium

A Grand Scriptorium lets several Book Keepers work from one collection of Pattern Leaves. Build a **Scriptorium Lectern**, a **Scriptorium Shelf**, a **Manuscript Archive**, a **Gnosis Conduit**, a **Book Keeper Nest** and a **Scribe’s Desk**. The Scribe’s Table from earlier chapters writes the leaves. The new Desk uses them.

1. In one row, place the Scriptorium Lectern, Gnosis Conduit and Book Keeper Nest. Place the Scribe’s Desk on top of the Nest. Put the Scriptorium Shelf behind the Lectern and the Manuscript Archive behind the Conduit. All six parts now touch through their faces. Open the Lectern to check that the hall reads **Assembled**.
2. Connect the hall to an ordinary library with an Archive Shelf and storage volumes. Supply its library with one oak log. Inscribe an oak-plank Pattern Leaf at a Scribe’s Table, then use that leaf on the Scriptorium Shelf. The Shelf holds nine physical leaves and the Archive holds eighteen. Opening either lets you rearrange or retrieve its leaves.
3. In **Keeper** mode, use your Bookmarker on a Book Keeper and the new Desk to assign the worker. Give it a path to the Desk. At the Scriptorium Lectern, choose **Open orders** and request oak planks. A successful batch files four planks in the connected library.
4. Expand the hall with more face-connected Shelves for patterns, or another Nest with a Desk on top and its own Keeper for simultaneous work. A single Keeper assigned to several desks still serves one desk at a time. One Scriptorium Lectern governs each connected hall.

For a processing lane, open an idle Desk and use its mode button, or sneak-use it with an empty hand. In **Processing** mode it reads the shared machine leaves. Place a machine behind the Desk, or bind another machine’s sided input and output using the Bookmarker. A second staffed processing desk can run a separate machine from the same physical leaf. Removing a required part pauses the desks. Rebuilding the hall resumes existing jobs with their saved materials.

![A furnished Grand Scriptorium in Minecraft](guide/chapter-workstations.png)

![Grand Scriptorium hall controls](guide/grand-dashboard.png)

## Chapter 14 · Beyond the Pages

A Spatial Atlas moves a rectangular section of your build. The Lesser, standard, Greater, and Grand editions can hold up to 3, 7, 15, and 31 blocks along each axis. Smaller selections work in every edition.

1. Use an empty atlas on your Spatial Lectern to bind it. Use it on the two opposite corner blocks of your build, then use the lectern again to capture. Keep the lectern outside the selection and both corners within 64 blocks of it.
2. Use the filled atlas on a block face. The space touching that face becomes the lowest northwestern corner of the restored build. Use the bound lectern again to restore. The build keeps its original orientation.
3. To move farther away, including into another dimension, sneak-use the filled atlas on a Spatial Lectern you own at the destination. Each claim can be restored once. If the space is obstructed, clear it or mark a new destination and try again.

Chests and barrels retain their inventories. Library shelves retain mounted volumes, and Bookmarker links move when both ends are inside the selection. Include both halves of beds, doors, and double chests. Clear living creatures, players, item frames, and loose items from both footprints. The whole destination, including every planned air gap, must be clear and loaded.

Disconnect links that leave the selection. Detach crafting wings, finish queued Words and Arcane jobs, and dismiss stationed Scribes. Disassemble an active Armillary and empty its XP buffer before moving its controller or bound frame. Spatial Lecterns, unbreakable blocks, and stations with unsupported persistent data stay in place.

## Chapter 15 · Words of Creation

Connect the lectern to your library and point its reading surface toward the square it should affect. Use it with an empty hand for one operation, or give it a redstone pulse. Each rising edge requests one operation. Use it while holding an item to read its settings.

Each recipe combines a vanilla lectern, a book, one Gnosis and the ingredient below, in any arrangement.

| Lectern | Ingredient | Setup and operation |
| --- | --- | --- |
| Lectern of Manifestation | Sticky piston | Sneak-use a sample to select a stored item. Each activation places one matching block in the empty front square. A fluid sample selects one bucket (1,000 mB) from connected fluid storage. Sneak-use with an empty hand to switch to dropping one item. |
| Lectern of Dissolution | Iron pickaxe | Sneak-use a mining tool to install it. Sneak-use a block to restrict harvesting to that block. The lectern mines the square ahead, wears its tool and files the resulting drops. Sneak-use an empty hand to retrieve the tool, then again to clear the filter. |
| Summoning Lectern | Ender pearl | Mount a filled Creature Transporting Atlas on a connected shelf. Activation releases its creature into the front square and leaves the atlas on its shelf. |
| Binding Lectern | Lead | Mount an empty Creature Transporting Atlas on a connected shelf. Bring an eligible creature into the front square and activate the lectern to capture it in the atlas. |

Either creature lectern accepts a filled Creature Transporting Atlas as a species sample when you sneak-use it. An empty hand clears the filter. Tamed animals, bound familiars and commissioned Grand Librarians can be recorded by their patron. If you want to alternate capture and release, make room for the creature at the front of each lectern.

The placing player owns the lectern. Its owner can change settings with Charter editing rights. Grant withdrawal for Manifestation, deposit for Dissolution, and both permissions for the creature lecterns. A redstone pulse uses the Charter’s automation permissions. If drops do not fit, a later activation retries filing them. The owner can also sneak-use an empty hand to retrieve them. If a fluid placement is blocked, the reserved fluid can be returned to storage by sneak-using an empty hand or recovered with a compatible empty container.

![The four Words of Creation lecterns](guide/words-of-creation.png)

## Chapter 16 · The Grand Librarian

Craft a Librarian’s Commission with a Book and Quill above a Master Index, an iron block on each side of the Index, and a Nether Star below it. Use the Commission on a Catalogue Lectern you can edit, then use it on clear ground within 32 blocks of the lectern. Leave a three-block-wide space with four blocks of headroom. The ancient golem carries an amethyst lantern on its cane and wears the robes of its office.

Use an empty hand on your Librarian to open its register. The left page counts connected shelves, blank volumes, vacant bays, catalogues, pending orders, desks awaiting a Keeper, and nearby idle Keepers. Sneak-use a stack on the Librarian to set a stock target for that exact item and its components. The initial target is the size of the stack in your hand. The right page shows the current quantity and lets you halve, double, or clear the target.

| Register control | What it does |
| --- | --- |
| Fetch blank volume | Moves an actual blank Storage Volume from indexed stock into a vacant shelf bay. You can also hand a blank to the Librarian. |
| Assign blank volume | Reserves an uninscribed volume for the watched item. Its count starts at zero. If all mounted volumes are spoken for, the Librarian can fetch a blank from indexed stock. |
| Request stock | Orders a batch from a staffed catalogue, Enchanter's Archive, or Gnosis Press when stock is below the target. Further requests wait for the pending batch. The owner receives a toast when the order succeeds. |
| Assign idle Keeper | Assigns an owned, available Book Keeper to an unstaffed catalogue or relieves a Keeper shared by busy desks. To enroll a new Keeper, select it with the Bookmarker in Keeper mode, then use the Bookmarker on the Librarian. |
| Supervision | Periodically checks the stock target and dispatches available staff. Supervision starts switched off. |

The Librarian occasionally approaches its owner and shows a volume from the library. Use an empty hand to inspect it. The original stays on its shelf. To move the Librarian to another library, use the Recovery Wand, redeploy the bound item on clear ground, then mark the new Catalogue Lectern with a Bookmarker and use it on the Librarian. The register and ownership survive the move.

The Recovery Wand also carries an Arcane Scribe. Redeploying it restores the same Scribe, its owner, remaining happiness, and assignments. A station resumes work when the Scribe is back within reach in the station’s dimension.

![The Grand Librarian and its lantern cane](guide/grand-librarian.png)

## Build the Sidereal Armillary

The non-fueled Large Armillary Sphere is now the **Sidereal Armillary Controller**. Existing spheres keep their locations and attunements. Each controller powers one hollow **5 × 5 × 5** instrument with seven independently rotating rings. The Rudimentary Armillary keeps its fuelled operation.

![A formed Sidereal Armillary with its seven rings and buffered experience](guide/armillary-observatory.png)

1. Place the controller in the exact centre of the intended cube. The bottom of the frame is **two blocks below** it, and the top is **two blocks above** it.
2. Place **eight Sidereal Keystones**, one at each corner. Along every edge, fill the three positions between its keystones with **Sidereal Struts**. All twelve edges together use **36 struts**. Leave the faces and interior open, including the space under the controller.
3. Use the controller with an empty hand. An incomplete build projects a blueprint for 20 seconds. Gold outlines mark missing struts, violet marks missing corners, and red marks misplaced or obstructing blocks. When the layout is complete, using the controller aligns the struts and starts the rings. All 36 struts and eight keystones then disappear from view. The controller and rings remain visible.
4. Set the Bookmarker to **Library** mode, select a Catalogue Lectern, then select the controller. Mount an Experience Volume on a connected shelf. The generator files raw XP into storage while its structure is loaded, including while its owner is offline.

| Material | Survival recipe | Output |
|---|---|---|
| Sidereal Alloy | Copper ingot, gold ingot, amethyst shard and Gnosis | 4 alloy |
| Sidereal Strut | Two Sidereal Alloy and a lightning rod | 4 struts |
| Sidereal Keystone | Two Sidereal Alloy, polished deepslate and an amethyst shard | 2 keystones |

### Generation and storage

Production is measured in raw XP points per second. The rate is **base × dimension multiplier × 2^(sum of bonuses)**. With default settings, the base is 1 XP/s. A sky bonus requires a clear path above **all 25 columns** of the cube. Glass blocks and glass panes are permitted.

| Dimension | Base multiplier | Bonuses added to the exponent |
|---|---:|---|
| Overworld | 1 | Night +3, clear sky +1.5, Deep Dark +10 |
| Nether | 0.5 | None |
| End | 2 | End Highlands +3, clear sky +1.5, controller within 30 blocks of the dimension’s bottom +10 |

For example, a roofed Overworld installation outside the Deep Dark generates **1 XP/s by day** and **8 XP/s by night**. At the default dimension height, the End’s void bonus includes controller Y 0 through 30. Partial points carry over between seconds.

When linked storage fills or disconnects, the controller holds up to **30,970 XP**, the exact cost of reaching player level 100 from zero. Its green XP clump grows with the stored amount. Once both destinations fill, production waits for room. Power any exterior keystone with redstone to pause generation. The rings continue turning and stored XP can still move into linked volumes.

### Controller controls

Open a formed controller with an empty hand. Sneak-use also opens the controls on an incomplete build. **Show blueprint** highlights the remaining positions. The withdrawal buttons move **1, 10, 100, 1,000, or all** buffered XP directly to the player, subject to the Library Charter. **Keep area ticking** opts the machine into loading the chunks occupied by its footprint. Distant connected shelves and machines need their own loaded chunks.

**Disassemble** in the controller, or break a piece of the frame, to stop production. The buffered whole XP points appear as collectible orbs at the controller. Disassembly releases the Armillary’s chunk tickets. The surviving struts and keystones become visible for repairs. Correct the frame and use the controller again to reform it.

Server settings include `siderealBaseXpPerSecond`, `siderealNetherMultiplier`, `siderealEndMultiplier`, `siderealSkyExponent`, `siderealNightExponent`, `siderealDeepDarkExponent`, `siderealEndHighlandsExponent`, `siderealEndVoidExponent`, and `allowSiderealChunkLoading`.

![Unassembled blue-grey struts and keystones ready to form](guide/sidereal-frame.png)

## The Enchanter and the Allay Scribe

To teach an Archive, connect an Enchantment Catalogue to the same library and use an enchanted book on it. One book teaches every enchantment it carries. The Archive remembers the names when mined and placed elsewhere. A wholly familiar book gives the teacher half its inscriptions’ XP value. A mixed book teaches its new entries. A single learned rank unlocks the higher ranks of scalable enchantments. Single-rank enchantments stay at I.

For a hand inscription, open the Archive, choose a hotbar item, select an enchantment and its rank, then use **Inscribe**. The Archive debits library XP first. **XP: on/off** controls whether it may draw a shortfall from your character. The setting follows the player. You pay the raw XP difference between the existing rank and the new rank. A rank above the enchantment’s original cap also costs one Gnosis. **Strip** removes the selected enchantment. You receive a book with that enchantment, or half its XP value if your library already holds a book with the enchantment at any rank.

| Enchantment rank | I | II | III | IV | V | VI | VII | VIII | IX | X |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Equivalent player level | 10 | 20 | 30 | 40 | 50 | 60 | 70 | 80 | 90 | 100 |
| Cumulative raw XP | 160 | 550 | 1,395 | 2,920 | 5,345 | 8,670 | 12,895 | 18,020 | 24,045 | 30,970 |

**Build a working station.** Place four Arcane Plinths against the north, east, south and west faces of the Archive at the same height. Swap any ordinary plinth for an upgrade. The Concordance Plinth permits additional equipment and enchantment combinations. An Ominous Plinth, crafted using an Ominous Binding made from an Ominous Bottle, permits adding or stripping curses. A Chorus Plinth allows up to four items to be worked at once. A server can set individual enchantment caps and compatibility exclusions in its Scriptorium configuration.

**Commission a Scribe.** Give a Book and Quill to an empty-handed Allay. Select the Scribe and then the Archive with a Bookmarker in Keeper mode. You can assign a Gnosis Press the same way. A Scribe serves one waiting station at a time. A Familiar Font can make it Happy, shortening a three-second inscription to 2.4 seconds. The Recovery Wand lets its owner carry and redeploy it.

**Order a loadout.** At the Scribe’s Table, select the magical pattern mode. Provide a blank Pattern Leaf, an example of the exact starting item in the first template slot, and an enchanted reference in the output template slot. File the written leaf by using it on the Archive. The Patterns view can now order that item, show its pending quantity and cancel a commission to return the reserved ingredient. The station accepts up to twelve leaves. Sneak-use the Archive with an empty hand to collect a returned item or retrieve the last leaf. A Gnosis Press has a built-in order for one gold ingot and library XP. No processing catalogue is required for either station.

Pipes can supply a matching ingredient to input slot 0 and take the finished item from output slot 1. An unattended order draws XP from the library. An unpaid order returns its actual ingredient and pauses automatic retries. Replenish XP, then place a fresh order yourself or sneak-use the station empty-handed to rearm it. A successful player order sends its completion toast to the requester. 

**Books above their usual cap are a gamble.** Nine times out of ten the pages dissolve and the entire cost is spent. A successful attempt yields a Reinforced Enchanted Book. The risk applies to books. Equipment inscriptions use the usual payment and compatibility checks.

![An Arcane Scribe with the Enchanter and Gnosis Press](guide/arcane-workshop.png)


## Chapter 11 — The Connected Library

![Illuminated Index showing 73 shards next to the Lodestone, Charter and Branch Library](guide/connected-library.png)

### Connect two libraries

Place a **Branch Library** in each library. A Branch connects through an adjacent library block or a Bookmarker link to a Catalogue Lectern. Craft **two Interdimensional Codices** together from two books, an ender pearl and one Gnosis. Use the stack on the first Branch, then carry the marked codex to the second. Either branch can be in another dimension.

Open each Branch to choose which **storage** and **patterns** it shares with its partner. Both switches start on. For example, leave only Patterns enabled at a Nether workshop to let an Overworld library commission its Keeper using the Overworld library’s stock. The completed items return through the ordering library. A shared pattern still needs its assigned Keeper and, for processing, its actual machine.

The Branch screen shows its partner’s dimension, coordinates and connection status. Unloaded branches drop out of the catalogue until they are loaded again. Removing either codex severs the pair. Eject the other codex at its own Branch to recover the second book. An unused marked codex whose pair was dissolved can be cleared by sneak-using it in the air.

![Live Branch Library export controls and Nether partner coordinates](guide/branch-exports.png)

### Give players and machines access

Place a **Library Charter** in the physical library you want to govern. The placer owns it. Its five switches grant **withdrawal**, **deposit**, **crafting orders**, **pattern editing** and **remote access** independently. Local visitors can browse immediately. Grant them the actions they should be able to perform. A wireless Compendium or a visiting branch also needs remote access at its destination.

Use the arrows to select Visitors, Automation, an online player, or someone previously assigned personal rules. **Use visitor rules** removes an individual override. The owner retains all five permissions. Unchartered libraries keep their open access. New Charters grant automation the four local actions. Multiple Charters on one physical network require permission from each. An unloaded Charter keeps its recorded rules.

![Library Charter at GUI scale 3 with deposits enabled for visitors](guide/library-charter.png)

### Keep a branch awake

Place a **Lodestone of Remembrance** in the chunk you want to keep ticking. It starts off. Open it and enable **Keep loaded** to keep its own chunk active, including inventories, machines and familiars inside the area. The radius controls let you include neighboring chunks. With the standard server settings, each player may activate four Lodestones across all dimensions and select a 1 × 1 or 3 × 3 area at each. The server can disable loading or change the limits using `enableRemembranceLoading`, `maximumRemembranceRadius` and `remembranceLimitPerPlayer`. Reducing the radius releases the outer chunks. Switching the stone off or breaking it releases its tickets.

### Put a stock count on the wall

Connect an **Illuminated Index** and sneak-use a sample on it. The sample stays in your hand. The face shows the selected item and its live quantity across the storage it can see. Custom names and other item components distinguish otherwise identical stacks. A filled bucket selects a fluid in mB. A typed resource volume can select XP, energy or another supported resource.

Enable **Direct access** in the Index to withdraw one item with an empty hand, fill a suitable container for the displayed fluid, or use a Pattern Leaf to request one crafting batch. Sneak-use an empty hand to reopen settings. **Withdraw stack** takes up to one stack of the selected item, and **Order one batch** commissions its assigned catalogue. The user’s Charter permissions apply to both actions.

![Illuminated Index controls for 73 amethyst shards](guide/illuminated-index.png)

### Rebinding Table

The table’s collision shape follows its legs, worktop and binding press. Grass and neighboring blocks remain visible through the openings. Existing placed tables pick up the change as soon as the world opens.

![Daylight passes between the legs of a Rebinding Table on grass](guide/rebinding-day.png)
![Grass remains visible under the binding press in the rain](guide/rebinding-rain.png)

## Chapter 10 — The Familiar

![Standard Combiner, Grand Combiner and Familiar’s Font in the Minecraft exhibit](guide/familiar-workshop.png)

### Feed the familiars

Craft a **Familiar’s Font** with two copper ingots, Gnosis, chiseled stone bricks and three smooth stone slabs. The Font feeds an owned Bookworm or assigned Book Keeper within eight blocks when it comes within reach. An idle familiar can walk to the basin. A familiar already working can take a serving within reach and carry on.

One serving costs **100 mB of liquid experience or one Gnosis**. The Font holds 4,000 mB and a stack of Gnosis. Use an Experience Volume on it to pour 20 mB per stored XP point. Buckets and fluid pipes also work. Servers can extend the accepted fluids through the `scriptorium:familiar_food` fluid tag. A broken Font drops its Gnosis and carries the liquid in the block item.

Right-click the Font to see its tank and the number of Happy familiars nearby. **Library supply** starts off. Switch it on to draw a serving from linked fluid storage, five XP points from Experience Volumes, or one stored Gnosis after the local supply runs short. A serving gives ten minutes of **Happy** by default, with 25% faster travel and library work. The familiar returns to **Neutral** and continues its usual work when the bonus expires. Sneak-use Gnosis on your familiar to read the timer.

![Font inventory with Gnosis, liquid experience and the nearby Happy count](guide/familiars-font.png)

### Work breaks

An idle Bookworm can approach its owner and wait for scritches. Right-click it with an empty hand during the invitation. An idle Book Keeper occasionally raises a small gift and brings it to its owner. Accept it with an empty hand or let the Keeper hand it over. The gift is a newly generated piece of paper, a stick, a feather, an iron or gold nugget, or a rare amethyst shard. The drop is reserved for its owner. The default gift interval is twenty to thirty minutes, with a 1-in-256 chance of amethyst per gift. Available work takes priority over a visit.

![Book Keeper presenting a gift beside a Bookworm waiting for scritches](guide/familiar-visits.png)

### Train a worker

Craft a vanilla enchanted book with **one book, one Gnosis and the ingredient below**. Each recipe produces rank I and unlocks in the recipe book when you acquire Gnosis. Combine matching books in an anvil for a higher rank. Use an enchanted book on your own tamed Bookworm or assigned Keeper. A recovered familiar also accepts compatible books in an anvil. A familiar retains its training and its happiness deadline through pickup and release.

| Familiar | Enchantment | Training ingredient | Effect |
| --- | --- | --- | --- |
| Bookworm | Haste I–III | Sugar | Adds 15% travel speed and transfer rate per rank. |
| Bookworm | Burden I–III | Chest | Raises a parcel from 16 items to 32, 48 or 64, subject to destination space. |
| Bookworm | Discernment I | Spyglass | With the Bookmarker in Filter mode and a sample in the offhand, sneak-use the worker to cycle exact components, any variant of that item, and its item tags. |
| Bookworm | Recall I | Ender pearl | Can jump to a safe, loaded space beside a route endpoint at least eight blocks away. The cooldown is 30 seconds. |
| Bookworm | Conservation I | Honeycomb | Sneak-use a stack to keep that many matching items at pickup. Repeat the same amount to clear it. An empty main hand and an offhand sample also work. |
| Bookworm | Acquisition I–III | Hopper | Expands the loose-item collection radius around pickup from two blocks to four, six or eight. It respects player-reserved drops. |
| Book Keeper | Diligence I–III | Clock | Adds 15% to crafting and machine service rate per rank. Machines retain their own processing times. |
| Book Keeper | Multitasking I–II | Crafting table | Writes up to two or three available crafting batches per work cycle at its current catalogue. One Keeper still serves one station at a time. |
| Book Keeper | Scholarship I–III | Bookshelf | Learns one extra crafting pattern per rank. Use an inscribed leaf on the worker. Sneak-use an empty hand to retrieve the most recently learned leaf. |
| Book Keeper | Substitution I | Birch sapling | Can use an unmodified alternative from storage when the written recipe accepts it and produces the exact same output. Named and enchanted materials keep their identity. |
| Book Keeper | Foresight I | Redstone comparator | Sets available ingredients aside for the oldest waiting batch at the catalogue it serves. They survive a restart. Cancelling returns them, and breaking the catalogue drops them. |

The server settings `familiarHappinessTicks`, `familiarHappySpeedPercent` and `keeperGiftCooldownTicks` control the mood duration, speed bonus and minimum gift interval. The maximum gift interval is 1.5 times the configured minimum.

### Orders and catalogues

A successful order shows its owner a Minecraft toast with the filed item and quantity. A multi-batch Fulfilment Seal order gives one toast when all its batches finish. Machine orders wait for output space. The server saves receipts for players who are away and delivers them on return. Automatic Requester stocking is silent.

![Native order completion toast for four sticks](guide/order-complete.png)

The standard **Combiner Catalogue** now shares the Grand Combiner’s dark oak, spruce, vellum and brass. Each of its six cubbies shows the leaf actually filed in that slot. Existing catalogues keep their facing, patterns, assigned Keeper and orders.

![Empty, half-full and full six-bay Combiner Catalogues beside the Grand Combiner](guide/combiner-catalogues.png)

## Update 9 — The Industrious Scribe

The **Processing Catalogue** sends counted ingredients to external machines and files what they produce. A single order can pass through a machine and then a crafting recipe. The **Grand Combiner Catalogue** holds 18 crafting patterns. A standard Combiner and a Processing Catalogue each hold six.

![Processing Catalogue, Grand Combiner and Master Index in a working library](guide/industrious-workshop.png)

### Run your first furnace order

1. Connect a Processing Catalogue and a shelf with Item Volumes to your lectern through adjacency, Index Inlay or Bookmarker links. File two raw iron and leave room for an ingot.
2. Place a furnace behind the Processing Catalogue, on the side opposite its decorated front. Put coal in the furnace. The catalogue feeds the top face and reads the bottom face. For a remote setup, cycle the Bookmarker to **Machine input**, mark the machine face, then use it on the catalogue. Repeat in **Machine output** mode for the return face. Each link uses the configured Bookmarker range, normally 32 blocks. Marking the same face again restores that link's adjacent default.
3. At the Scribe's Table or the lectern's Patterns page, choose **Machine pattern**. Click a raw iron sample into either of the first two rows. Put an iron ingot in the first slot of the bottom row. Left-click copies the full held count and right-click clears the sample. Place a blank Pattern Leaf in **Blank** and press **Inscribe**. JEI can also transfer smelting, blasting and smoking recipes into this page.
4. File the inscribed leaf in the Processing Catalogue. In **Keeper** mode, use the Bookmarker on a Book Keeper, then on the catalogue. Open **Orders** at the lectern or use the **Master Index** to request the ingot. The furnace consumes one raw iron and its own fuel. One raw iron remains on the shelf.
5. To order nuggets directly, file the ingot-to-nuggets crafting pattern in a connected Combiner and assign a Keeper. Ordering nuggets now lets the library smelt first and craft second.

![Counted inputs and outputs on a machine pattern](guide/machine-pattern.png)

### Machine inputs, returns and Keepers

A pattern holds up to six counted item inputs and three counted item outputs. The first output names the recipe. **Wait for all** requires every listed return. **Chance byproducts** requires the first output and collects any of the listed secondary outputs present when that batch completes. Extra units of a listed product are collected with the batch. Give a reusable catalyst a guaranteed return slot when the machine physically sends it back.

Use dedicated machine faces or staging containers. An occupied input slot that accepts an ingredient, or a previous matching product at the return face, keeps a new batch waiting. Set up the external machine's fuel, power, rotation, fluid and chemical supplies through its usual connections. For belt lines, put a dedicated inventory at each end and let the machine's logistics move the items between them. Separate buffers also suit recipes that return an input catalyst. The catalogue transfers items through NeoForge's sided item-handler capability.

A Book Keeper can serve several Combiners and Processing Catalogues. It selects the closest eligible request and uses request age to break distance ties. Its front quills write at a crafting catalogue. At a working processor it lifts its quills and watches the machine. A sleeping machine chunk or a full return library allows the Keeper to serve another eligible station. When the machine is available or the library has room, it resumes. Separate Keepers can work separate machines.

The catalogue records unsent ingredients, outstanding returns and collected items. A saved batch resumes from that state. A full library keeps the physical output in the catalogue, including when a matching Volume of Oblivion is mounted. Breaking the catalogue drops its held stock and physical pattern leaves. Ingredients already delivered to a machine stay there. A reserved machine endpoint belongs to one active catalogue, including across a world restart.

![Processing Catalogue showing a live job and its two sided connections](guide/processing-catalogue.png)

### Indexes, orders and stock

| Tool or block | In-game use |
| --- | --- |
| **Master Index** | Place it on the network to search all filed patterns by item name or registry ID. Each result shows stock and queued batches. Hover its icon for the station coordinates. Order one batch at a staffed catalogue. |
| **Scribe's Ledger** | Use on a desk to bind it and view waiting and active work. Use it in the air within Bookmarker range to reopen the same loaded library. Cancel one waiting batch at a time. |
| **Sentinel Lectern** | Choose an item, enter a stock threshold and press **Set target**. It emits redstone strength 15 below the threshold. **Invert threshold** makes it signal at or above that amount. |
| **Recursive Manuscript** | Use it in the air with a target in the opposite hand. Use on a library desk to preview the batch count and first workstation in a feasible chain. Sneak-use to submit one order. |
| **Enchanted Quill** | Hold an inscribed leaf in the opposite hand and use the quill with a blank leaf in your inventory. The copy retains input quantities, output components and byproduct settings. |
| **Fulfilment Seal** | Use it in the air with the desired stack in the opposite hand. Use it on a library desk to queue enough batches for that quantity. Existing stock and outstanding batches count toward the request. Use it again when ready to collect exactly the recorded amount. |

![Master Index listing the connected catalogues' patterns](guide/master-index.png)

![Scribe's Ledger tracking a live furnace batch](guide/scribes-ledger.png)

![Sentinel Lectern set to signal when iron stock falls below eight](guide/sentinel-threshold.png)

Recipes for all eight additions unlock when you obtain Gnosis. For example, combine a Combiner Catalogue, hopper, copper ingot and Gnosis for the Processing Catalogue. For the Grand Combiner, combine a Combiner Catalogue, chiseled bookshelf, diamond and Gnosis.

## Update 8 - The Archivist

### Holding a familiar or a Book Shield

The Bookworm Cocoon, Book Keeper Binding and both recovered familiars sit on the player's visible hand in first person. The pose follows the player's chosen main arm, sleeve, equip animation and swing. A shield can occupy the other hand. The Book Shield uses Minecraft's shield grip and poses in both hands, lowered and blocking.

![Book Keeper on the player's visible hand with a Book Shield in the other hand](guide/keeper-in-hand.png)

![The vanilla shield and Book Shield lowered and blocking in the same hand](guide/shield-comparison.png)

### Appendix Lectern

Place the lectern against the face of a chest, barrel, drawer or fluid tank you want to catalogue. Connect the Appendix to your library by touching another library block or by making a standard Bookmarker link from a Catalogue Lectern. Open either lectern to browse the combined catalogue. The external container keeps the actual items. Breaking the link removes its entries. A double chest appears once even if both halves have an Appendix.

To bind a distant container, set the Bookmarker to **Library**, use it on the container face, then sneak-use it on the Appendix. Repeat the same binding to restore the adjacent face. The usual Bookmarker range applies and both endpoints must be loaded. The selected face determines which machine slots can accept or release items.

The **Resources** bookmark displays attached tanks. Hold a fluid container and use **+** to deposit into that tank or **-** to draw from it. Using a fluid container directly on the Appendix transfers with the connected library. Item and fluid pipes can use the Library Interface. A Book Keeper can supply a recipe from an external inventory and return its output there.

![Remote barrel and compaction entries at the Catalogue Lectern](guide/appendix-catalogue.png)

### Compaction Volume

Mount a Compaction Volume and deposit any form in a reversible 2 by 2 or 3 by 3 crafting chain. The volume records a single balance and offers it in each available form. Eighteen iron ingots appear as two iron blocks, eighteen ingots or 162 nuggets. Withdrawing one block and seven nuggets leaves 74 nuggets, enough for eight whole ingots.

The base volume holds eight normal stacks of the densest form at default settings. Large, Grand and Master books each multiply the previous capacity by four. The active recipes must return the exact ingredients, quantities and components without leftovers. If a recipe pack removes a conversion, its base units remain recoverable. Sneak-use a depleted book to clear its binding.

### Indexing Bookmark and Volume of Oblivion

Hold the Indexing Bookmark in your main hand. These controls change its settings. Use the bookmark on the front of a particular shelf bay to apply them to its mounted volume. The sample stays in your hand.

| Offhand | Use in air | Sneak-use in air |
| --- | --- | --- |
| Sample item or filled fluid container | Copy its exact filter | Clear the filter |
| Empty | Cycle Normal, High and Low priority | Toggle reservation |

Higher-priority volumes fill first. At equal priority, a reserved volume gets the first matching deposit. A reserved volume with no filter holds its space open until assigned. For fluid volumes, a filled container selects its fluid.

Mount a **Volume of Oblivion** and apply a filter to designate overflow. The library fills eligible volumes and external storage first. Only the remaining quantity of the exact item or selected fluid is destroyed. An unassigned Volume of Oblivion accepts nothing. Applying a water-bucket filter designates both that item and water transferred through the fluid interface. A specific tank row in the Resources tab operates directly on that tank.

### Rebinding Table

Place the source book on the left and a compatible destination of the same family on the right. **Transfer contents** consolidates both books into the destination if everything fits. The source returns empty and both bindings retain their names and indexing settings. Conflicting contents or insufficient space leave both books intact.

**Upgrade source** advances the left-hand volume one capacity tier and keeps its contents. In Survival, carry three pristine volumes identical to the source tier, one Gnosis and the material below. The three spare volumes and both reagents are consumed together. Closing the table returns your books.

| Upgrade | Material |
| --- | --- |
| Base to Large | Diamond |
| Large to Grand | Diamond block |
| Grand to Master | Netherite ingot |

![The Rebinding Table with a filled source and a larger destination](guide/rebinding-table.png)

| Crafting recipe | Ingredients in any arrangement |
| --- | --- |
| Appendix Lectern | Lectern, hopper, Gnosis |
| Rebinding Table | Crafting table, leather, book, Gnosis |
| Compaction Volume | Book, piston, Gnosis |
| Volume of Oblivion | Book, obsidian, lava bucket, Gnosis |
| Indexing Bookmark | Paper, gold nugget, green dye, Gnosis |

## Update 7 · The Scholar's Armaments

Craft a Book Helmet, Chestplate, Leggings and Boots from vanilla books and Gnosis in the corresponding armor shapes. Together they provide seven armor points, the same as leather, and each piece is unbreakable. The Bookmark Sword has iron sword damage, attack speed and durability. The Book Shield blocks and wears like a vanilla shield. Obtain Gnosis to unlock all six recipes in the recipe book.

Each piece raises the effective level of its multi-level enchantments by one. A Bookmark Sword inscribed with Sharpness X hits with Sharpness XI. The Archive shows both levels before inscription, and the item's tooltip shows the effective level. Archiving and anvil work use the written level. Single-level enchantments such as Mending stay at I.

![Book armor, Bookmark Sword and Book Shield equipped](guide/scholars-armaments.png)

### Lectern grid

Open the **Storage** bookmark and select **Grid** beside the page number. Each page displays up to 40 distinct item variants. Search by item name or registry ID. Hover an item for its exact quantity. Select **List** to return to the book layout. The lectern remembers each player's preference across sessions.

| Action | Grid control |
| --- | --- |
| Withdraw a stack to the cursor | Left-click an item with an empty cursor |
| Withdraw one to the cursor | Right-click an item with an empty cursor |
| Send the withdrawal directly to inventory | Hold Shift while clicking an item |
| Deposit the stack on the cursor | Left-click any grid cell, including an empty one |
| Deposit one from the cursor | Right-click any grid cell |
| Deposit an inventory stack | Shift-click the stack in the inventory |

Bookmark labels use the available width of each visible tab. Adding the crafting, cartography and enchanting desks keeps the whole row readable at GUI Scale 3.

![The Catalogue Lectern in grid view](guide/lectern-grid.png)

### Familiar recovery and deliveries

Craft a **Recovery Wand** on a diagonal with a stick at the bottom, a book in the center and Gnosis at the top. Use it on a Bookworm or Book Keeper with one free inventory slot. Use the bound familiar on a clear block face to release it. The player who recovered it can redeploy it in the same save, including across dimensions. A familiar keeps its identity, name, owner, cargo and assignments. A moved familiar can resume an existing assignment when the destination is reachable in its assigned dimension. A blocked placement leaves it in your inventory. Both the crafted deployment items and recovered familiars show miniature versions of the creature models in your hand.

A Bookworm checks destination capacity before picking up a parcel. If space disappears in transit, it keeps the remainder until delivery is possible. A Keeper can complete one crafting batch per tick. Among equally distant eligible stations, it favors the oldest request. On the **Orders** tab, select the minus beside a queued pattern to cancel one pending batch.

## Update 6 · The Enchanter’s Archive

Craft the **Enchanter’s Archive** in any arrangement with an enchanting table, a book, an amethyst shard and one Gnosis. Place it against an Archive Shelf, Index Inlay or Catalogue Lectern, or use a Bookmarker to link a lectern to the archive across an aisle.

Mount a vanilla enchanted book in a shelf bay, or file an enchanted book or piece of equipment in a Storage Volume. The archive reads the strongest available copy of each enchantment. Removing the last source removes it from the archive. Inscriptions leave the source intact.

1. Carry a single compatible tool, weapon, armor piece or book in a hotbar slot. Carry one Gnosis for an inscription above the enchantment's original maximum.
2. Open the archive or the **Enchant** bookmark on a connected Catalogue Lectern. Choose the archived enchantment with the first pair of arrows, the hotbar slot with the second, and the resulting level with the third.
3. Select **Inscribe**. The total XP curve uses player levels 10, 20 and onward through 100 for enchantment levels I through X. Upgrades cost the difference between the two milestones. For example, a fresh level I costs 160 XP and II to III costs 845 XP. Writing X from scratch costs 30,970 XP. Each operation above the original enchantment cap also costs one Gnosis. Connected Experience Volumes pay first, then the player pays any remainder. Creative inscription is free.

An archived Sharpness II can write I or II onto a fresh sword. Applying it to a Sharpness II sword can produce III. An archived Sharpness V unlocks VI with 15 full Archive Shelves and X with 75. Each full shelf has a book in all six bays. The amount stored inside each book does not affect shelf occupancy. Single-level enchantments such as Mending stay at I. The table checks the target item’s supported enchantments and the registry’s incompatibility rules, including for modded enchantments.

The server settings are `archiveShelvesPerExtraLevel` (15), `archiveMaximumLevel` (10) and `archiveAllowIncompatibleEnchantments` (false).

![Enchantment selection and cost at the archive](guide/enchanters-archive.png)

A paired wireless Diamond Compendium can open **W → Enchant** from its backpack while the lectern, archive and source shelves are loaded.

![Enchanting in the wireless Compendium wing](guide/wireless-enchanting.png)

Book Keepers now use a friendly creature class. Iron golems leave them alone. Existing Keepers keep their entity IDs and assignment data.

## Reading desks and workshops

Across the top of a Catalogue Lectern, ribbon bookmarks open storage, crafting, patterns, maps, orders, and resources as available. Connecting a Cartographic Lectern moves filled maps into a two-page Maps tab. Turn pages or take the map on either side. Disconnecting the reader restores those entries to ordinary storage.

Use the Press, Requester, Interface, Combiner, or Armillary with an empty hand to open its book-style controls. The Interface accepts an item filter. Creature and Seed Atlas tooltips show the subject and remaining loaded shelf time until the next drop. To release a transported creature, use its atlas on a clear block face or aim into open space.

![The map desk, press, scribe's table and automation furniture in the Minecraft renderer](guide/workstations.png)

## Armillary spheres

Use the Rudimentary Armillary empty-handed and select **Attune**. Each sphere grants its online owner one level every twenty fueled minutes by default. Use furnace fuel to add burn time. **XP output** sends the raw points to connected Experience Volumes first. The Sidereal Armillary uses the hollow frame, environmental rates and controls described above.

## Library automation

Open the **Patterns** bookmark or a standalone **Scribe's Table**. Place samples in the 3x3 ghost grid, put a blank Pattern Leaf in the blank slot, select **Inscribe**, and take the written leaf from the output. JEI's plus button can also copy a recipe to the template. Each Combiner Catalogue holds six physical leaves.

Craft a Book Keeper Binding from Gnosis, a book, a spider eye and two string. In **Keeper** mode, use the Bookmarker on the Keeper, then mark each Combiner Catalogue it should serve. You can also mark a catalogue first and then the Keeper. Sneak-use the selected Keeper's marker on one catalogue to remove that assignment. Open **Orders** at a lectern or combiner to queue one batch of a stored pattern. The Keeper waits between jobs and walks to the nearest reachable assigned catalogue with work. A single Keeper can make intermediate recipes at another assigned catalogue. Give it a walkable route to each workstation.

Open a **Requester** to configure up to sixteen rows. Click a row with an item on your cursor to set its exact variant. Enter the quantity and select **Set target**. Right-click a row to clear it. The Requester orders one batch every two seconds while below target. The Library Interface connects the item collection to hoppers and modded item pipes. Open it to set a filter. Existing 1.4.0 Requester targets migrate to the first row.

Hatch a **Bookworm Cocoon** and tame the Bookworm with Gnosis. Use the Bookmarker in the air to select **Pull**. Use the marker on the worm and then mark the pickup inventory face, or mark the face first and then the worm. Repeat in **Push** mode with the destination inventory. In **Filter** mode, hold a sample in your offhand and use the Bookmarker on the worm to toggle that item. An empty whitelist accepts everything. An empty-hand interaction makes the worm sit or resume. It carries up to sixteen items on a trip and can collect loose items near its pickup point.

![The book-coated Bookworm and the inkwell Book Keeper rendered with the game models](guide/workers.png)

## Atlases and optional collections

* **Creature Atlas** - use a blank atlas on a living mob while carrying one of each item in its registered drop table. The atlas lists missing offerings in chat. A successful binding consumes the offerings and the specimen. Coloured sheep require their own wool. While shelved in a loaded chunk, the atlas slowly produces one random item from the recorded list. Conditional entries are counted as possible drops. Mods that generate drops solely in custom Java events can supply additional drops outside that list.
* **Creature Transporting Atlas** - use it on a creature to capture it and on a clear block face to release it with its original identity and data. This version transports one living creature. Crafting it alone erases a captured creature.
* **Seed Atlas** - use a blank atlas on a crop or plant. For trees, first use it on the sapling and then on a grown trunk. It reads the actual trunk, nearby leaves and registered drops. Capacity upgrades leave the production interval unchanged. The default for both producers is one item per ten loaded minutes.
* **Atlas of Travel** - open the book and select **Mark here** while standing on the destination. Browse saved coordinates and select **Travel** with one Gnosis in your inventory. Destinations can be in other dimensions. Install this atlas in a Compendium chapter socket to use it as a tab.
* **Map Atlas** - right-click the atlas in your inventory with filled maps on the cursor, or file the maps at the catalogue. The base holds 64 maps. A Cartographic Lectern displays two map pages at a time from linked Map Atlases. Sneak-use its book to open the ordinary catalogue.
* **Wireless Compendium** - craft a Diamond Compendium, netherite ingot, Wither-bound Creature Atlas and Warden-bound Creature Atlas together. Its backpack and installed chapters carry over. Sneak-use it on a Catalogue Lectern, then choose the **W** tab from the Compendium. The lectern and shelves must be loaded. The default is one XP point per fifty individual items transferred. Unspent fractions are credited to the book. Browsing costs nothing.
* **Optional volumes** - with Mekanism, make a Chemical Volume using a blank base Storage Volume, Gnosis and an osmium ingot. With Ars Nouveau, substitute a Source Gem. Chemical tubes and Source capabilities access mounted books. A handheld Source Volume can draw from a Source Jar, or fill it on sneak-use. An Iron's Spells 'n Spellbooks scroll in the same recipe creates a volume for its spell school and files the scroll. A base school volume holds 64 individual scrolls. Actual Iron's spellbooks can be shelved, allowing compatible scrolls to occupy their unused spell slots. Locked spells stay with their native spellbook. Each integration and each standard spell school can be toggled in the server configuration.

Open the Creative inventory's **Scriptorium** tab, identified by its Catalogue Lectern icon, to browse the available content by family.

## Resource volumes and larger bindings

| Volume | Base | Large | Grand | Master |
| --- | ---: | ---: | ---: | ---: |
| Items, normal stacks | 8 | 32 | 128 | 512 |
| Fluids, mB | 8,000 | 32,000 | 128,000 | 512,000 |
| Electricity, FE | 32,000 | 128,000 | 512,000 | 2,048,000 |
| Experience, points | 256 | 1,024 | 4,096 | 16,384 |

To make a resource volume, combine a fresh base Storage Volume, Gnosis and a bucket for fluids, a redstone block for electricity, or an emerald for experience. To upgrade any family, craft four books of the same tier and family with one Gnosis and one catalyst. Use a diamond for Large, a diamond block for Grand and a netherite ingot for Master. Compatible contents carry over. Place a single volume alone in any crafting grid to erase its binding and **discard its entire contents**. Taking the result commits the reset.

Open **Resources** at a Catalogue Lectern and select the hotbar slot holding your bucket, fluid container or FE battery. Use the row controls to deposit or withdraw. XP transfers between the book and your experience bar. A handheld XP volume accepts experience on use and gives it back on sneak-use. Shelves expose their six mounted volumes to adjacent fluid and FE pipes on all sides.

For an Unending Volume, combine an empty Master Storage Volume with Gnosis and cobblestone, end stone or netherrack. Use an empty Master Fluid Volume and a water or lava bucket for an unlimited fluid source. The server option `enableUnendingVolumes` defaults to true. Turning it off also stops output from books already crafted. Each resource family's base capacity is configurable.

## Build your first library

1. Craft a Gnosis Press from a smooth stone slab, a gold ingot, a book and two planks. Use a gold ingot on it with at least one experience level to make Gnosis. Craft one Catalogue Lectern, one Archive Shelf, and one Storage Volume.
2. Place the shelf beside the lectern so that their blocks share a face. Point at one of the six openings on the front of the shelf and use the volume to shelve it.
3. Open the lectern and shift-click a stack of dirt in your inventory. The blank book becomes a *Volume of Dirt*, and the catalogue shows how much dirt it holds.
4. Left-click Dirt in the catalogue to take up to one stack into your inventory. Right-click for a single block. When your inventory has room for only part of a stack, the rest stays filed.
5. Add another blank volume for cobblestone, or another dirt volume once the first fills. If a matching volume has space, the lectern fills it before binding a blank.

![The catalogue displaying example entries in the Minecraft client](guide/catalogue.png)

## Crafting

These four starter recipes are shapeless. The recipe book unlocks them as you acquire their materials.

| Make | Ingredients |
| --- | --- |
| 1 Storage Volume | 1 book, 1 amethyst shard, 1 ink sac, 1 Gnosis |
| 1 Archive Shelf | 1 chiseled bookshelf, 1 gold nugget, 1 Gnosis |
| 1 Catalogue Lectern | 1 lectern, 1 book and quill, 1 amethyst shard, 1 Gnosis |
| 4 Index Inlay | Any combination of 4 wooden planks, 1 Gnosis |

## Books and capacity

A base Storage Volume holds **eight normal stacks of one exact item** by default. A dirt volume can hold 512 dirt. An ender pearl volume holds 128 pearls. A volume of identical pickaxes can hold eight. Names, damage, enchantments, potion contents, and other item components belong to the binding.

Each Archive Shelf holds **six volumes**. Six dirt volumes on one shelf hold 3,072 dirt. A collection of 60 different item variants needs at least ten shelves, even if there is only one of each item.

An emptied volume remembers its item. To reuse it for a different item, take it off the shelf, hold it, and sneak-use it in the air. The binding can be erased only when the count is zero. Volumes and items that disallow nesting, such as shulker boxes, cannot be filed inside another volume.

## Use the collection

| Action | Control |
| --- | --- |
| File an inventory stack | Shift-click it in the catalogue. |
| File a stack on the cursor | Click a catalogue entry with the stack on your cursor, or shift-click an inventory stack. |
| Withdraw from the catalogue | Left-click an entry for a stack, or right-click for one item. |
| Find an item | Type part of its name or registry ID in the search box. Use the arrows or scroll over the pages to browse. |
| See library size | Hover over the volume count in the lower right of the open book. |
| File directly into a shelved volume | Right-click its spine with the item in hand. |
| Remove a shelved volume | Right-click its spine with an empty main hand. |
| Use a portable volume | In your inventory, put an item stack on the cursor and right-click the volume. Right-click it with an empty cursor to take a stack out. |

## Lay out a grand library

The lectern indexes Archive Shelves, other Catalogue Lecterns, and Index Inlay joined face to face in any direction. Shelves can form entire walls. To cross an aisle, run a strip of Index Inlay beneath the floor, touching the lectern and the shelf wall. Ordinary bookshelves can fill the decorative spaces. Additional lecterns on the same network share the collection.

Only loaded chunks participate. A disconnected wing returns to the catalogue when its connection and chunks are available again. Its items stay inside its volumes throughout. Breaking an Archive Shelf drops the installed volumes with their bindings and counts intact.

Hoppers and NeoForge item pipes can insert into or extract from the six volumes on the particular Archive Shelf they touch. An empty shelf bay has no storage capacity until a volume is installed.

## Enchantment threads and the crafting lectern

Craft a Bookmarker from Gnosis, string, and a stick. Use it on a Catalogue Lectern, then on each Archive Shelf you want to connect. Repeating a pair unlinks it. Sneak-use in the air to clear the marker. Threads appear intermittently as enchantment glyphs. The default range is 32 blocks in one dimension.

Sneak-use a Storage Volume on the lectern to file it in the first free bay. Use a Chapter of Crafting on a placed lectern to add a crafting table on your left as you face the book. Open the left-hand wing or the **Craft** bookmark to use the full crafting grid. A compact grid is also available beside storage. Breaking the wing returns the chapter. With JEI installed, hover a catalogue entry and use its recipe or uses key. JEI recipe transfer can fill the grid from your inventory and connected shelves.

Hold an opaque full block in your off hand and sneak-use the Bookmarker on an Index Inlay to disguise it. Repeat with an empty off hand to clear it. With Fusion installed, enable **Scriptorium  Connected Shelves** under Resource Packs for continuous shelf siding.

## Compendium

Craft a Copper Compendium using a book, leather, two copper ingots and a Gnosis. Use it in hand or press the configurable **Open Compendium** key (B by default). Curios adds a dedicated Compendium slot. Equip the book there to wear its oversized tier-colored binding on your back. Copper has 36 slots, iron 54, gold 81, and diamond 108. Combine a bag with a Gnosis and four of the next material to upgrade it with all contents and chapters intact.

![Diamond Compendium equipped in the Curios slot, viewed from behind in game](guide/worn-diamond.png)

![Copper, iron, gold and diamond Compendium bindings](guide/compendium-bindings.png)

Place chapters in side sockets. Their top tabs unfold a workstation beside the backpack. You can move ingredients directly between them and keep the current backpack page. Fold the wing with x or select another tab. Unused workstation inputs return to your inventory. Chapters use a book, Gnosis and a crafting table, stonecutter, smithing table or cartography table. The Chapter of Map Filling uses a compass and updates maps in the carried bag as you explore.

![The crafting wing open beside the Diamond Compendium backpack](guide/crafting-wing.png)

The server generates `scriptorium-server.toml` with settings for base volume size, Bookmark range, and the Gnosis level cost. Reducing capacity preserves previously filed items.

## Build from source

With Java 21 installed, open the repository root and run `gradlew.bat build` on Windows or `sh gradlew build` on macOS or Linux. The JAR is written to `build/libs/`. The first build downloads the development dependencies. Run `gradlew.bat runGameTestServer` or `sh gradlew runGameTestServer` for the Minecraft integration tests.

## License

Scriptorium is released under [the Unlicense](LICENSE).
