package dev.scriptorium;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
final class CompatChecks {
    static void spells(GameTestHelper h){
        var scroll=new ItemStack(io.redspace.ironsspellbooks.registries.ItemRegistry.SCROLL.get());
        io.redspace.ironsspellbooks.api.spells.ISpellContainer.createScrollContainer(io.redspace.ironsspellbooks.api.registry.SpellRegistry.FIREBOLT_SPELL.get(),2,scroll);
        var book=new ItemStack(io.redspace.ironsspellbooks.registries.ItemRegistry.DIAMOND_SPELL_BOOK.get());var p=new BlockPos(2,2,2);h.setBlock(p,Scriptorium.SHELF.get());ShelfEntity shelf=h.getBlockEntity(p);
        h.assertTrue(Atlases.shelfable(book),"Iron spellbook can mount");shelf.mount(0,book);
        try(var idx=new LibraryIndex(h.getLevel(),shelf.getBlockPos())){h.assertTrue(idx.file(scroll)==1,"Filled actual spell slot");idx.refresh();
            h.assertTrue(idx.count(new ItemKey(scroll))==1&&idx.withdraw(new ItemKey(scroll),1).getCount()==1,"Actual scroll round trip");
            String expected=IronBridge.family(IronBridge.school(scroll));var dedicated=new ItemStack(Volumes.at(expected,0));var ice=new ItemStack(Volumes.at(expected.equals("school_ice")?"school_fire":"school_ice",0));int fire=Atlases.insert(dedicated,scroll,1,false),cold=Atlases.insert(ice,scroll,1,false);h.assertTrue(fire==1&&cold==0,"Exact school filtering "+IronBridge.school(scroll)+" "+IronBridge.family(IronBridge.school(scroll))+" "+fire+"/"+cold);}
    }
    static void chemicals(GameTestHelper h){
        var p=new BlockPos(2,2,2);h.setBlock(p,Scriptorium.SHELF.get());ShelfEntity s=h.getBlockEntity(p);s.mount(0,new ItemStack(Volumes.at("chemical",0)));
        var hand=h.getLevel().getCapability(mekanism.common.capabilities.Capabilities.CHEMICAL.block(),s.getBlockPos(),Direction.WEST);
        var oxygen=new mekanism.api.chemical.ChemicalStack(mekanism.api.MekanismAPI.CHEMICAL_REGISTRY.get(net.minecraft.resources.ResourceLocation.parse("mekanism:oxygen")),700);
        h.assertTrue(hand!=null&&hand.insertChemical(oxygen,mekanism.api.Action.EXECUTE).isEmpty()&&hand.extractChemical(700,mekanism.api.Action.EXECUTE).getAmount()==700,"Mekanism gas transacts through shelf");}
    static void source(GameTestHelper h){
        var p=new BlockPos(2,2,2);h.setBlock(p,Scriptorium.SHELF.get());ShelfEntity s=h.getBlockEntity(p);s.mount(0,new ItemStack(Volumes.at("source",0)));
        var cap=h.getLevel().getCapability(com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry.SOURCE_CAPABILITY,s.getBlockPos(),Direction.WEST);
        h.assertTrue(cap!=null&&cap.receiveSource(700,false)==700&&cap.extractSource(250,false)==250&&cap.getSource()==450,"Real Source capability");}
}
