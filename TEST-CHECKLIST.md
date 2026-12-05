# Scriptorium 1.0.0 Release playtest

Minecraft 1.21.1 with NeoForge 21.1.249 or later in the 21.1 series. For multiplayer, use the same Scriptorium version on the server and each client.

## Field guide and server tick changes

- [ ] Preview the Gnosis Press in a crafting grid, then take the output. The guide arrives when the output is taken. Repeat at an upgraded crafting lectern, shift-click the output and try with another player. Only the first craft per player awards a guide, including after a server restart.
- [ ] Fill every inventory slot before a first craft. Pick up the owner-reserved guide at your feet. Use a plain book on an already placed Press to bind a replacement.
- [ ] Open the written guide at GUI scales 2, 3 and 4. Follow the chapter links, select a topic, then use Topics and Chapters to return. The bottom navigation must fit on each page with the default font.
- [ ] Connect a Library Interface to differently named versions of one item. Simulate and complete withdrawals, empty the last matching volume, replace the shelf, and refill it. Observe live counts and sorting through the same interface.
- [ ] Place a remote crafting order. Revoke the buyer’s remote access through the Charter while it waits. The next operation must respect the new permissions. Test restocking after a Bookworm has left its reserved pickup quantity in several slots.
- [ ] Build a high glass roof over an Armillary and add then remove an opaque block below it. Starlight follows the obstruction. Load a previously formed structure and check its hidden frames.

## Chapters 17 and 18

- [ ] Load an existing 1.16.0 world with a formed Armillary. Inspect it from every side and look directly at a strut. The controller and seven rings are visible. Open the controller and check its stored XP. Disassemble to reveal the blue-grey frame, then form it again. Break one corner across a chunk boundary and check the surviving pieces after reloading the chunks.
- [ ] Put six folios in a Combiner Catalogue. Walk around both sides, look down across the cap and shelf boards, and repeat with a Grand Combiner. Check both near and far views for flicker.
- [ ] Compare the inventory art in the creative tab, JEI if installed, the lectern and the hotbar. Look for the green edge and animated glint on Gnosis. Hold a Book Keeper, Bookworm and Book Shield in both hands.
- [ ] Put ten apples in a locked hotbar slot and ten in an unlocked inventory slot. File them at a Deposit Lectern, unlock the hotbar slot and repeat. Pair a Courier Satchel, pick up an item in range, then repeat while paused and outside 32 blocks.
- [ ] Pin an item with a Favourite Bookmark and use a second player to check that the pin belongs to the first player. Find its shelf with a Volume Locator. Read the Register and compare the Chronicle before and after a file, withdrawal and order.
- [ ] Copy settings from a Requester to a second Requester. Survey a small build with an Architect’s Index and compare its material bill against the Register.
- [ ] Reserve five units of an ingredient with a Conservation Seal and order a craft that would spend the reserve. Check that an ordinary player withdrawal still succeeds. Mount a Recovery Volume, interrupt an in-progress machine job, and reclaim the exact component-bearing stack where applicable.
- [ ] Ring a Library Bell while your Bookworm has a delivery and your Keeper has an assignment. Check that the items and the assignments survive the recall.
- [ ] Locate a Lost Library in new terrain. Look for timber matching the local tree population, two red-eyed guardians and physical loot inside removable volumes. Return after a world restart. In an Ars Nouveau installation, also try a dominant Archwood biome.

## Chapters 12–16 and the Armillary

- [ ] Upgrade a copy of a 1.11 world. Compare the books, filed stock, machine templates and Keeper assignments before and after a second launch.
- [ ] Install the new Compendium chapters and switch between them at GUI scale 3. Try replenishment, filtered collection and returning through a bound home. Revoke a Charter grant with the interface still open and repeat the affected action.
- [ ] Assemble a Grand Scriptorium with two desks, two nests and two Keepers. Run a pair of orders from one pattern. Unstaff one desk or remove a required block mid-order, rebuild and check all inputs and outputs.
- [ ] Capture a supported volume shelf or chest with a Spatial Atlas. Restore it at a clear site, verify contents and try using a copy of the filled atlas again. Check a blocked or protected destination, an unloaded corner and a region containing an active Armillary frame.
- [ ] Supply and pulse each of the four Words lecterns. Compare the source and destination counts, damage on the actual tool, and the released creature’s identity. Test a protected target and a full output inventory.
- [ ] Commission a Grand Librarian. Open its register, set a stock target, revoke access and use the Recovery Wand. Check that ownership, identity and stock target survive redeployment.
- [ ] Put a controller at the center of a hollow 5 × 5 × 5 frame. With a strut missing, open the blueprint. Complete all edges, form the instrument and inspect the seven rings and XP readout. Link a volume, power a corner, unload/reload, and compare buffered plus banked XP. Break one strut and collect the buffered XP once.
- [ ] Teach the Archive two enchantments with one book. Move it and inspect its learned list. Test rank X, an individual removal, library-first payment and the personal XP switch. Use a pen-and-book Allay Scribe to complete a magical pattern and compare receipts between players.
- [ ] Fill a Chorus station with four valid inputs and interrupt it across a save. Confirm that it charges each successful item exactly once and that an unpaid item returns without an automatic retry.

## The Connected Library

- [ ] Place a Rebinding Table on grass beside a Scribe’s Table and a Combiner. Inspect the gap below the work surface during daylight and rain. Check the inventory icon and first-person model.
- [ ] Install a pair of codices in two Branch Libraries in different dimensions. Compare the stock from both lecterns, then switch the exports individually. Test storage only, patterns only and both. A second path to the same stock should count each item once.
- [ ] Order a furnace product through a patterns-only branch. Keep the commissioning library and the workshop loaded. Confirm that the furnace takes the ingredient once, the output reaches the ordering library, and only the player who placed the order receives the completion toast.
- [ ] Grant another player deposit, then withdrawal, then remote access. Keep a lectern open while changing the grants. Check a wireless Compendium and a pipe independently. Revoke a grant and repeat before and after a restart.
- [ ] Eject one codex and inspect the partner. Both physical books should be recoverable. Unload a paired branch without an active Lodestone and browse the other branch. Its status should show the unloaded partner.
- [ ] Enable a Lodestone, change its radius, reopen the world and check that a distant machine still ticks. Disable it and break a second active stone. Check that their tickets are released and the per-player limit can be reused.
- [ ] Select a named item and a filled bucket on an Illuminated Index. Change stock through the lectern. Check the physical count, one-item withdrawal, bucket transfer, stack button and order button. Repeat after disabling direct access.
- [ ] Open a 1.10 world with filed books, machine patterns and an assigned Keeper. Check those entries and assignments again after saving in 1.11.

## The Familiar

- [ ] Open an existing world with a six-bay Combiner. Match the visible folios to the actual slots on all four block facings. Add and remove a leaf, then save and reopen.
- [ ] Link a Font. Fill it with a liquid XP bucket or an Experience Volume. An empty bucket recovers 1,000 mB. Confirm the Gnosis count, tank, nearby Happy count and opt-in supply switch at GUI scales 2, 3 and 4.
- [ ] Feed two workers from one Font. Expect one serving each and the normal Neutral rate after expiry. With local supplies exhausted, test the network switch using Gnosis and a linked Experience Volume. Break and place a partly filled Font.
- [ ] Give each familiar one compatible enchanted book, then try a different owner and an already mastered book. Try rank upgrades in an anvil on a recovered worker. Reopen the world and check training, Scholarship leaves and the Happy timer.
- [ ] Compare courier parcel size, transfer rate, loose pickup radius, tag matching, source minimum and a long Recall route. Check that a named stack stays distinct in exact mode, and that a protected Keeper gift stays available to its recipient.
- [ ] Give a Keeper two catalogues and queue ordinary and machine patterns. Check extra batches at one station, a memorized pattern, a valid wood substitution and a named ingredient that should stay in storage.
- [ ] Interrupt a Foresight batch after only one ingredient is available. Test cancellation, breaking the desk and saving before the second ingredient arrives. Count the physical stock before and after each route.
- [ ] Have two players independently submit an order for the same item. Let one finish, cancel a waiting one and let the other player reconnect. Check the recipient, quantity and absence of duplicate toasts. Fill a processor’s destination first and make room later.
- [ ] Let the Keeper present a gift and an idle worm request scritches. Accept both with an empty hand, then give the workers an eligible task. Confirm their working animations resume.
- [ ] Check that a fresh automatic Requester and a queue carried forward from 1.9 complete silently. Submit an eight-plank Fulfilment Seal order and expect one toast after the second four-plank batch.

## The Industrious Scribe

- [ ] Inscribe a furnace pattern using both a manual ghost sample and a JEI smelting transfer. File it in a Processing Catalogue, assign a Book Keeper and request an ingot from a remote linked lectern.
- [ ] Starting with two raw iron and fuel, submit one batch and quit while the furnace has its first raw iron. Reopen. Expect one ingot in the library and one raw iron still on the shelf.
- [ ] Link separate input and output faces with the Bookmarker. Test a Create Millstone under rotational power and a powered Mekanism Crusher with configured item sides. One cobblestone should become one gravel through either machine.
- [ ] Give one Keeper both a processor and a Grand Combiner. Queue a second recipe while the Keeper is supervising a live furnace. Check that writing starts after the active machine batch is collected. Fill the return shelf, request another independently storable item at the Combiner and check that the blocked result stays safe.
- [ ] Use a pattern with guaranteed co-products. Supply the first return, restart, then supply the second. Repeat using **Chance byproducts** with no secondary return and with extra units of the primary. Check the final counts and confirm that a filtered Volume of Oblivion cannot discard a held result.
- [ ] File an ingot-to-nuggets pattern, supply raw iron, then preview and submit the chain with the Recursive Manuscript. Expect nine nuggets from one raw iron. Test a missing ingredient and a circular pattern without removing stock.
- [ ] Fill the eighteenth Grand Combiner bay, reopen it, then edit separate bays from two menus. Search the Master Index for a registry ID, open the Scribe's Ledger, cancel one waiting order, and reopen the bound ledger inside and outside its range.
- [ ] Set a Sentinel target of six planks. Use the Fulfilment Seal twice with six selected and two logs available. Expect two four-plank crafting batches, six planks delivered, two remaining, and the correct redstone output before and after inversion.
- [ ] Use an Enchanted Quill on an inscribed leaf with one blank in inventory. Confirm both copies retain their counts and byproduct mode. Attempt the same operation without a blank in survival.
- [ ] Open Patterns at GUI scales 2, 3 and 4. Check the mode and byproduct controls, ghost slots, output preview and inscription. Inspect each new block and item in the creative tab.

## Earlier chapters

- [ ] Hold the Bookworm Cocoon and Book Keeper Binding in each hand. Repeat with a recovered familiar, a left-handed player and a shield in the other hand. Check that the player's skin and sleeve meet the model while moving and swinging.
- [ ] From the same camera position, compare the Book Shield and vanilla shield in each hand, both lowered and blocking.
- [ ] Place an Appendix against a barrel. Deposit and withdraw a named item. Mark a different barrel face and sneak-use the Appendix to bind it. Restart the world, then repeat the binding to restore the adjacent face.
- [ ] Connect both halves of a double chest through separate Appendices. An item should appear once. Remove the chest and confirm the open catalogue updates.
- [ ] Link a fluid tank to an Appendix. Transfer a bucket each way through Resources. Try a different fluid after the tank changes, then test a pipe connected to the Library Interface.
- [ ] Store 18 iron ingots in a mounted Compaction Volume. Withdraw one block and seven nuggets, restart and check for 74 nuggets or eight whole ingots. Offer a renamed block and a one-way crafting ingredient.
- [ ] Set a high-priority reserved bay, then apply an exact filter to a Volume of Oblivion. Fill local storage, leave two spaces in an external barrel and deposit six matching items. Check for two in the barrel, four discarded and unrelated named variants safely returned. Repeat with a nearly full tank and a filled-container filter.
- [ ] At the Rebinding Table, consolidate two compatible books, try an incompatible pair and upgrade with exactly the required supplies. Check quantity, names, filters and the returned source binding.
- [ ] Supply a Keeper entirely from an external barrel. Try a four-output recipe with only two spaces free. The ingredients should remain until the complete output fits.

- [ ] Connect the crafting, cartography and enchanting desks and check the full seven-tab row at GUI scales 2, 3 and 4. Open each available bookmark.
- [ ] Switch the Storage page to Grid, search for a named item and a registry ID, check the full quantity on hover, withdraw one or a stack, then deposit into an empty cell. Rejoin and check that your layout persists and another player's view is independent.
- [ ] Equip all four Book Armor pieces and check seven total armor points. Block with the Book Shield and use the Bookmark Sword. Compare written Sharpness X with effective XI and Mending I with its ordinary behavior.
- [ ] Fund a fresh X inscription with exactly 30,970 XP and one Gnosis. Repeat with one fewer XP and check the source, tool and reagent. An upgrade from IX to X should charge only the difference between player levels 90 and 100.
- [ ] Recover a named Bookworm mid-delivery and a Keeper assigned to two catalogues. Quit and reopen the world before releasing them. Check UUID, ownership, parcel, filter, route and stations. Try a full inventory, blocked placement and repeated use of a copied bound item.
- [ ] Fill the delivery inventory, then open three spaces. The worm should withdraw only three items. Remove the destination mid-trip and restore it after a reload. Check that combined source, destination and cargo counts stay constant.
- [ ] Queue a four-output craft with space for only two. Try cancelling, requeuing and reopening the world. Free four spaces and confirm exactly one batch commits.
- [ ] Place an iron golem beside a Book Keeper. Leave them together, then introduce a husk. The Keeper should remain unharmed while the golem defends against the husk. Check that an existing Keeper in an upgraded world still serves its assigned Combiner Catalogues.
- [ ] Craft an Enchanter’s Archive from an enchanting table, a book, an amethyst shard and one Gnosis. Connect it to a Catalogue Lectern and Archive Shelf, either face-to-face or with a Bookmarker link. A connected lectern should gain an Enchant bookmark.
- [ ] Mount a Sharpness enchanted book directly in one shelf bay. Carry a single sword in your hotbar, some Gnosis and XP. Choose the sword, Sharpness and a level, then select Inscribe. Verify the sword, original book, Gnosis count and XP balance. Repeat with an enchanted item filed inside a Storage Volume.
- [ ] Apply a stored Sharpness II to a Sharpness II sword to obtain III. With a stored Sharpness V, check the available maximum at 14 and 15 fully occupied shelves. Try removing the last mounted book before confirming VI. The full-shelf count should update, the higher level should become unavailable and the attempted upgrade should spend nothing.
- [ ] Check that Mending stays at I and that mutually exclusive enchantments are rejected with default settings. Remove the only reference or the reagents and compare inventory and XP before and after an attempted inscription.
- [ ] Partially fund an inscription with a connected Experience Volume. The archive should draw the balance from the player. Attune an Armillary, switch XP output to library first, and fill its connected XP volumes. Overflow should reach the attuned player.
- [ ] Open the wireless Compendium, choose W and Enchant, and inscribe from its side wing. The backpack should remain open. Disconnect the archive and confirm the remote action becomes unavailable.
- [ ] With Ars Nouveau installed, file a Mana Boost book and apply it to compatible armor. On a multiplayer server, try concurrent inscriptions against a nearly empty XP volume and confirm that charges and results agree on both clients.
