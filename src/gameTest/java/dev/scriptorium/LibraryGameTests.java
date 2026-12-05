package dev.scriptorium;

import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

@GameTestHolder("scriptorium")
@PrefixGameTestTemplate(false)
public final class LibraryGameTests {
    private static final BlockPos DESK = new BlockPos(1, 2, 1);
    private static ItemStack book() { return new ItemStack(Scriptorium.VOLUME.get()); }
    private static ItemKey key(Item item) { return new ItemKey(new ItemStack(item)); }
    private static ShelfEntity shelf(GameTestHelper h, BlockPos pos) {
        h.setBlock(pos, Scriptorium.SHELF.get());
        return h.getBlockEntity(pos);
    }
    private static LibraryIndex open(GameTestHelper h) {
        h.setBlock(DESK, Scriptorium.LECTERN.get());
        return new LibraryIndex(h.getLevel(), h.absolutePos(DESK));
    }
    private static Player reader(GameTestHelper h) {
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        p.setPos(Vec3.atCenterOf(h.absolutePos(DESK)));
        return p;
    }

    @GameTest(template = "room")
    public static void singleTypeCapacityAndErase(GameTestHelper h) {
        ItemStack volume = book();
        ItemStack dirt = new ItemStack(Items.DIRT, 64);
        for (int i = 0; i < 8; i++) h.assertTrue(StorageVolume.insert(volume, dirt, 64, false) == 64, "Eight full stacks fit");
        h.assertTrue(StorageVolume.insert(volume, dirt, 1, false) == 0, "Full book refused surplus");
        h.assertTrue(StorageVolume.insert(volume, new ItemStack(Items.STONE), 1, false) == 0, "Other item refused");
        for (int i = 0; i < 8; i++) h.assertTrue(StorageVolume.extract(volume, 512, false).getCount() == 64, "Normal withdrawal limit");
        h.assertTrue(StorageVolume.insert(volume, new ItemStack(Items.STONE), 1, false) == 0, "Empty binding retained");
        Player p = reader(h);
        p.setItemInHand(InteractionHand.MAIN_HAND, volume);
        p.setShiftKeyDown(true);
        volume.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        h.assertTrue(StorageVolume.inscription(volume) == null, "Empty binding erased");
        h.assertTrue(StorageVolume.insert(volume, book(), 1, false) == 0, "Volume nesting rejected");
        h.succeed();
    }

    @GameTest(template = "room")
    public static void portableVolumeInventoryClicks(GameTestHelper h) {
        Player player = reader(h);
        var inventory = player.getInventory();
        var menu = player.inventoryMenu;
        inventory.setItem(9, book());
        menu.setCarried(new ItemStack(Items.DIRT, 17));
        menu.clicked(9, 1, net.minecraft.world.inventory.ClickType.PICKUP, player);
        h.assertTrue(menu.getCarried().isEmpty() && StorageVolume.inscription(inventory.getItem(9)).count() == 17, "Inventory click filed the cursor stack");
        menu.setCarried(new ItemStack(Items.STONE, 5));
        menu.clicked(9, 1, net.minecraft.world.inventory.ClickType.PICKUP, player);
        h.assertTrue(menu.getCarried().is(Items.STONE) && menu.getCarried().getCount() == 5
            && StorageVolume.inscription(inventory.getItem(9)).count() == 17, "Wrong item stayed on the cursor");
        menu.setCarried(ItemStack.EMPTY);
        menu.clicked(9, 1, net.minecraft.world.inventory.ClickType.PICKUP, player);
        h.assertTrue(menu.getCarried().is(Items.DIRT) && menu.getCarried().getCount() == 17
            && StorageVolume.inscription(inventory.getItem(9)).count() == 0, "Empty cursor retrieved the contents");
        h.succeed();
    }

    @GameTest(template = "room")
    public static void componentIdentityAndPersistence(GameTestHelper h) {
        ItemStack enchanted = new ItemStack(Items.IRON_PICKAXE);
        enchanted.enchant(h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.EFFICIENCY), 2);
        enchanted.setDamageValue(19);
        enchanted.set(DataComponents.CUSTOM_NAME, Component.literal("East Wing"));
        ShelfEntity shelf = shelf(h, DESK.east());
        shelf.mount(4, book());
        h.assertTrue(shelf.insert(4, enchanted, 1, false) == 1, "Tool filed");
        ItemStack other = enchanted.copy();
        other.setDamageValue(20);
        h.assertTrue(shelf.insert(4, other, 1, false) == 0, "Different damage refused");
        other = enchanted.copy(); other.remove(DataComponents.ENCHANTMENTS);
        h.assertTrue(shelf.insert(4, other, 1, false) == 0, "Different enchantments refused");
        other = enchanted.copy(); other.set(DataComponents.CUSTOM_NAME, Component.literal("West Wing"));
        h.assertTrue(shelf.insert(4, other, 1, false) == 0, "Different name refused");
        var regs = h.getLevel().registryAccess();
        var saved = shelf.saveWithFullMetadata(regs);
        var restored = (ShelfEntity)BlockEntity.loadStatic(shelf.getBlockPos(), shelf.getBlockState(), saved, regs);
        h.assertTrue(restored != null && ItemStack.matches(enchanted, restored.extract(4, 1, false)), "Tool components survived shelf NBT");
        ItemStack portable = shelf.unmount(4);
        ItemStack restoredItem = ItemStack.parse(regs, portable.save(regs)).orElseThrow();
        h.assertTrue(ItemStack.matches(enchanted, StorageVolume.extract(restoredItem, 1, false)), "Portable book survived item NBT");
        h.succeed();
    }

    @GameTest(template = "room")
    public static void routingSplitsAndMultipleReaders(GameTestHelper h) {
        try (var index = open(h); var second = new LibraryIndex(h.getLevel(), h.absolutePos(DESK))) {
            h.setBlock(DESK.east(), Scriptorium.INLAY.get());
            ShelfEntity shelf = shelf(h, DESK.east(2));
            shelf.mount(0, book()); shelf.mount(4, book());
            shelf.insert(4, new ItemStack(Items.DIRT, 64), 64, false);
            for (int i = 0; i < 7; i++) index.file(new ItemStack(Items.DIRT, 64));
            h.assertTrue(StorageVolume.inscription(shelf.book(0)) == null, "Matching volume filled before blank");
            h.assertTrue(index.file(new ItemStack(Items.DIRT, 7)) == 7, "Full volume overflowed into another");
            second.refresh();
            h.assertTrue(second.count(key(Items.DIRT)) == 519, "Second reader counted both volumes");
            h.assertTrue(second.withdraw(key(Items.DIRT), 64).getCount() == 64, "Second reader withdrew a real stack");
            index.refresh();
            h.assertTrue(index.count(key(Items.DIRT)) == 455, "First reader observed withdrawal");
            h.setBlock(DESK.east(), Blocks.AIR);
            h.assertTrue(index.withdraw(key(Items.DIRT), 1).isEmpty(), "Broken aisle immediately disconnected shelf");
            h.setBlock(DESK.east(), Scriptorium.INLAY.get());
            index.refresh();
            h.assertTrue(index.count(key(Items.DIRT)) == 455, "Restoring the connection restored the catalogue");
        }
        h.succeed();
    }

    @GameTest(template = "room")
    public static void shelfClicksAndBreakPreserveVolumes(GameTestHelper h) {
        ShelfEntity shelf = shelf(h, DESK);
        Player p = reader(h);
        var block = Scriptorium.SHELF.get();
        var pos = shelf.getBlockPos();
        var hit = new BlockHitResult(Vec3.atLowerCornerOf(pos).add(0.2,0.8,0.0), Direction.NORTH, pos, false);
        p.setItemInHand(InteractionHand.MAIN_HAND, book());
        block.useItemOn(p.getMainHandItem(), shelf.getBlockState(), h.getLevel(), pos, p, InteractionHand.MAIN_HAND, hit);
        h.assertTrue(!shelf.book(2).isEmpty() && shelf.getBlockState().getValue(ArchiveShelf.OCCUPIED.get(2)), "Correct spine visible");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIRT, 26));
        block.useItemOn(p.getMainHandItem(), shelf.getBlockState(), h.getLevel(), pos, p, InteractionHand.MAIN_HAND, hit);
        h.assertTrue(p.getMainHandItem().isEmpty(), "Direct deposit consumed the input");
        block.useWithoutItem(shelf.getBlockState(), h.getLevel(), pos, p, hit);
        h.assertTrue(shelf.book(2).isEmpty() && StorageVolume.inscription(p.getMainHandItem()).count() == 26, "Removed intact book");
        block.useItemOn(p.getMainHandItem(), shelf.getBlockState(), h.getLevel(), pos, p, InteractionHand.MAIN_HAND, hit);
        h.getLevel().destroyBlock(pos, true);
        var drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(0.5),
            e -> e.getItem().getItem() instanceof StorageVolume);
        h.assertTrue(drops.size() == 1 && StorageVolume.inscription(drops.getFirst().getItem()).count() == 26, "Exactly one intact book dropped");
        h.succeed();
    }

    @GameTest(template = "room")
    public static void automationSimulationAndHoppers(GameTestHelper h) {
        ShelfEntity shelf = shelf(h, DESK);
        shelf.mount(0, book());
        IItemHandler handler = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, shelf.getBlockPos(), Direction.UP);
        h.assertTrue(handler != null, "NeoForge item capability present");
        ItemStack stack = new ItemStack(Items.APPLE, 4);
        h.assertTrue(handler.insertItem(0, stack, true).isEmpty() && StorageVolume.inscription(shelf.book(0)) == null, "Simulation did not bind the book");
        handler.insertItem(0, stack, false);
        h.assertTrue(handler.extractItem(0, 2, true).getCount() == 2 && handler.getStackInSlot(0).getCount() == 4, "Simulated extraction was read-only");
        h.setBlock(DESK.below(), Blocks.HOPPER);
        h.setBlock(DESK.above(), Blocks.HOPPER);
        HopperBlockEntity top = h.getBlockEntity(DESK.above());
        HopperBlockEntity bottom = h.getBlockEntity(DESK.below());
        top.setItem(0, new ItemStack(Items.APPLE, 3));
        h.succeedWhen(() -> h.assertTrue(top.isEmpty() && bottom.getItem(0).getCount() == 7 && handler.getStackInSlot(0).isEmpty(),
            "Hoppers filed and retrieved all seven apples"));
    }

    @GameTest(template = "room")
    public static void catalogueClicksAndFullInventory(GameTestHelper h) {
        try (var index = open(h)) {
            ShelfEntity shelf = shelf(h, DESK.east());
            shelf.mount(0, book());
            Player p = reader(h);
            var menu = new CatalogueMenu(3, p.getInventory(), index);
            p.getInventory().setItem(9, new ItemStack(Items.DIRT, 40));
            menu.quickMoveStack(p, 0);
            menu.updatePage();
            var page = menu.page();
            h.assertTrue(page.rows().size() == 1 && page.rows().getFirst().count() == 40 && p.getInventory().getItem(9).isEmpty(), "Shift-click filed 40 dirt");
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
            try {
                CataloguePackets.Page.CODEC.encode(buffer, page);
                h.assertTrue(page.equals(CataloguePackets.Page.CODEC.decode(buffer)), "Page survived network encoding");
            } finally { buffer.release(); }
            menu.take(page.ticket(), 0, true);
            h.assertTrue(p.getInventory().countItem(Items.DIRT) == 1, "Right-click withdrew one");
            for (int i = 0; i < 36; i++) p.getInventory().setItem(i, new ItemStack(Items.STONE,64));
            menu.take(page.ticket(), 0, false);
            index.refresh();
            h.assertTrue(index.count(key(Items.DIRT)) == 39, "Full inventory did not discard goods");
            p.getInventory().setItem(4, new ItemStack(Items.DIRT,60));
            menu.take(page.ticket(), 0, false);
            index.refresh();
            h.assertTrue(p.getInventory().getItem(4).getCount() == 64 && index.count(key(Items.DIRT)) == 35, "Only four items moved into a partial stack");
            menu.setCarried(new ItemStack(Items.DIRT, 3));
            menu.clickMenuButton(p, CatalogueMenu.FILE_CURSOR);
            index.refresh();
            h.assertTrue(menu.getCarried().isEmpty() && index.count(key(Items.DIRT)) == 38, "Cursor deposit balanced");
        }
        h.succeed();
    }

    @GameTest(template = "room")
    public static void pageSearchAndStaleClicks(GameTestHelper h) {
        try (var index = open(h)) {
            var first = shelf(h, DESK.east());
            var second = shelf(h, DESK.east(2));
            Item[] items = {Items.APPLE,Items.BONE,Items.CARROT,Items.DIRT,Items.EGG,Items.FLINT,Items.GOLD_INGOT,Items.HONEYCOMB};
            for (int i=0;i<items.length;i++) {
                (i<6 ? first : second).mount(i%6, book());
                index.file(new ItemStack(items[i],2));
            }
            Player p=reader(h);
            var menu=new CatalogueMenu(12,p.getInventory(),index);
            menu.updatePage();
            var firstPage=menu.page();
            h.assertTrue(firstPage.pages()==2 && firstPage.rows().size()==6, "Six entries per page");
            menu.clickMenuButton(p,CatalogueMenu.NEXT);
            menu.updatePage();
            h.assertTrue(menu.page().rows().size()==2, "Final two entries visible");
            menu.take(firstPage.ticket(),0,true);
            h.assertTrue(p.getInventory().isEmpty(), "Stale click did not take a different item");
            menu.search("minecraft:gold_ingot");
            menu.updatePage();
            h.assertTrue(menu.page().rows().size()==1 && menu.page().rows().getFirst().key().equals(key(Items.GOLD_INGOT)), "Registry ID search");
            menu.search("hOnEy");
            menu.updatePage();
            h.assertTrue(menu.page().rows().getFirst().key().equals(key(Items.HONEYCOMB)), "Case-insensitive name search");
        }
        h.succeed();
    }

    @GameTest(template = "room")
    public static void survivalRecipes(GameTestHelper h) {
        Item[][] ingredients={{Items.BOOK,Items.AMETHYST_SHARD,Items.INK_SAC,NewContent.GNOSIS.get()},
            {Items.CHISELED_BOOKSHELF,Items.GOLD_NUGGET,NewContent.GNOSIS.get()},
            {Items.LECTERN,Items.WRITABLE_BOOK,Items.AMETHYST_SHARD,NewContent.GNOSIS.get()},
            {Items.OAK_PLANKS,Items.BIRCH_PLANKS,Items.SPRUCE_PLANKS,Items.DARK_OAK_PLANKS,NewContent.GNOSIS.get()}};
        String[] names={"storage_volume","archive_shelf","catalogue_lectern","index_inlay"};
        for (int i=0;i<names.length;i++) {
            var stacks=new java.util.ArrayList<ItemStack>();
            for (Item item:ingredients[i]) stacks.add(new ItemStack(item));
            while (stacks.size()<9) stacks.add(ItemStack.EMPTY);
            var input=CraftingInput.of(3,3,stacks);
            var recipe=h.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING,input,h.getLevel()).orElseThrow();
            h.assertTrue(recipe.id().equals(Scriptorium.id(names[i])), "Correct survival recipe for "+names[i]);
            h.assertTrue(recipe.value().assemble(input,h.getLevel().registryAccess()).getCount()==(i==3?4:1), "Recipe count");
        }
        h.succeed();
    }

    @GameTest(template = "hall")
    public static void libraryBeyondOneChunk(GameTestHelper h) {
        try(var index=open(h)) {
            for(int x=2;x<33;x++) {
                for(int z=1;z<=3;z++) {
                    ShelfEntity shelf=shelf(h,new BlockPos(x,2,z));
                    shelf.mount(0,book());
                    shelf.insert(0,new ItemStack(Items.COBBLESTONE,64),64,false);
                }
            }
            index.refresh();
            h.assertTrue(index.shelfCount()==93 && index.count(key(Items.COBBLESTONE))==5952, "93 shelves indexed across chunk borders");
            h.assertTrue(index.withdraw(key(Items.COBBLESTONE),64).getCount()==64, "Cross-chunk retrieval");
        }
        h.succeed();
    }
}
