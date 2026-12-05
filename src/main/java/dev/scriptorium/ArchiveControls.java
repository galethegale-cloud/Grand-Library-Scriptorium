package dev.scriptorium;

import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.enchantment.Enchantment;
import net.neoforged.neoforge.network.PacketDistributor;

final class ArchiveControls {
    private final ContainerData data;
    private final int x, y, width;
    private int previousStatus = -1;
    private final Button apply,remove,xp;

    ArchiveControls(ContainerData data, int menu, int left, int top, int x, int y, int width, Consumer<Button> add) {
        this.data = data;
        this.x = x;
        this.y = y;
        this.width = width;
        int[] actions = {ArchiveSession.PREVIOUS_ENTRY, ArchiveSession.PREVIOUS_TOOL, ArchiveSession.LOWER};
        int[] rows = {18, 40, 63};
        String[] categories = {"enchantment", "hotbar slot", "level"};
        for (int i = 0; i < actions.length; i++) {
            int action = actions[i];
            int row = rows[i];
            String category = categories[i];
            for (int side = 0; side < 2; side++) {
                int id = action + side;
                var button = Button.builder(Component.literal(side == 0 ? "<" : ">"), b ->
                    Minecraft.getInstance().gameMode.handleInventoryButtonClick(menu, id))
                    .bounds(left+x+(side == 0 ? 0 : width-16),top+y+row,16,14).build();
                button.setTooltip(Tooltip.create(Component.literal((side == 0 ? "Previous " : "Next ") + category)));
                add.accept(button);
            }
        }
        apply = Button.builder(Component.literal("Inscribe"), b ->
            PacketDistributor.sendToServer(new ArchiveApply(menu, data.get(ArchiveSession.TICKET))))
            .bounds(left+x,top+y+108,width/3,16).build();
        add.accept(apply);
        remove=Button.builder(Component.literal("Strip"),b->Minecraft.getInstance().gameMode.handleInventoryButtonClick(menu,87)).bounds(left+x+width/3,top+y+108,width/3,16).build();
        remove.setTooltip(Tooltip.create(Component.literal("Remove this enchantment")));add.accept(remove);
        xp=Button.builder(Component.empty(),b->Minecraft.getInstance().gameMode.handleInventoryButtonClick(menu,86)).bounds(left+x+2*(width/3),top+y+108,width-2*(width/3),16).build();
        xp.setTooltip(Tooltip.create(Component.literal("Allow personal XP when library XP runs short")));add.accept(xp);
    }

    void draw(GuiGraphics graphics) {
        var mc = Minecraft.getInstance();
        var registry = mc.level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        int entryId = data.get(ArchiveSession.ENTRY);
        var entry = entryId == 0 ? java.util.Optional.<net.minecraft.core.Holder.Reference<Enchantment>>empty() : registry.getHolder(entryId-1);
        String name = entry.map(e -> e.value().description().getString()).orElse("No source");
        var lines = mc.font.split(Component.literal(name), width);
        if (lines.size() <= 2) {
            for (int i=0; i<lines.size(); i++)
                graphics.drawString(mc.font,lines.get(i),x,y+i*mc.font.lineHeight,0x4c3529,false);
        } else {
            BookStyle.fit(graphics,Component.literal(name),x,y,width,16,0x4c3529,false,false);
        }
        int centre = x + width/2;
        graphics.drawCenteredString(mc.font,"Entry",centre,y+20,0xff684c39);
        int slot = data.get(ArchiveSession.TOOL);
        graphics.renderItem(mc.player.getInventory().getItem(slot),centre-8,y+37);
        graphics.drawCenteredString(mc.font,"Slot "+(slot+1),centre,y+54,0xff684c39);
        int written = data.get(ArchiveSession.LEVEL);
        int effective = mc.player.getInventory().getItem(slot).getItem() instanceof Armaments.Scholarly
            ? entry.map(e -> Armaments.effective(e,written)).orElse(written) : written;
        String level = "Lv "+written+(effective != written ? " \u2192 "+effective : "");
        BookStyle.fit(graphics,Component.literal(level),x+17,y+65,width-34,11,0xff684c39,true,true);
        BookStyle.fit(graphics,Component.literal("Full shelves: "+data.get(ArchiveSession.SHELVES)),x,y+79,width,9,0x684c39,false,false);
        if (mc.player.isCreative()) {
            BookStyle.fit(graphics,Component.literal("Free in creative"),x,y+94,width,9,0x684c39,false,false);
        } else {
            if (data.get(ArchiveSession.REAGENT) != 0) graphics.drawString(mc.font,"1 Gnosis",x,y+89,0x684c39,false);
            graphics.drawString(mc.font,data.get(ArchiveSession.COST)+" XP",x,y+99,0x684c39,false);
        }
        int status = data.get(ArchiveSession.STATUS);
        remove.active=data.get(ArchiveSession.REMOVABLE)!=0;xp.setMessage(Component.literal(data.get(ArchiveSession.PERSONAL)==1?"XP: on":"XP: off"));
        apply.active = status == ArchiveSession.READY;
        if (status != previousStatus) {
            apply.setTooltip(Tooltip.create(Component.translatable("gui.scriptorium.archive.status."+status)));
            previousStatus = status;
        }
    }
}
