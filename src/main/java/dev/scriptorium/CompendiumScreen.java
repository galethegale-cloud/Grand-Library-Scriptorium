package dev.scriptorium;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class CompendiumScreen extends AbstractContainerScreen<CompendiumMenu>{
    private Button previous,next,wireless,fold,stoneBack,stoneNext;
    private final Button[] choices=new Button[9];
    private int drawnWing;
    private ArchiveControls archiveControls;
    private Button openArchive;
    private final java.util.Map<Integer,Button> utilityButtons=new java.util.HashMap<>();
    private net.minecraft.client.gui.components.EditBox search;
    private static final int LIB_X=235,LIB_Y=80;
    private int libraryRow(double x,double y){
        int dx=(int)Math.floor(x-leftPos-LIB_X),dy=(int)Math.floor(y-topPos-LIB_Y);
        return dx<0||dy<0||dx>=66||dy>=44||dx%22>=18||dy%22>=18?-1:3*(dy/22)+dx/22;
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(drawnWing==7&&(button==0||button==1)){
            int i=libraryRow(x,y);var page=menu.remotePage;
            if(i>=0&&page!=null){if(!menu.getCarried().isEmpty())press(62);
                else if(i<page.rows().size())net.neoforged.neoforge.network.PacketDistributor.sendToServer(new CataloguePackets.Take(menu.containerId,page.ticket(),i,button==1));return true;}
        }
        return super.mouseClicked(x,y,button);
    }
    @Override public boolean keyPressed(int key,int scan,int modifiers){
        if(drawnWing==7&&search!=null&&search.isFocused()&&key!=256){if(search.keyPressed(key,scan,modifiers)||minecraft.options.keyInventory.matches(key,scan))return true;}
        return super.keyPressed(key,scan,modifiers);
    }
    private final Button[] tabs=new Button[CompendiumMenu.SOCKETS];
    CompendiumScreen(CompendiumMenu m,Inventory i,Component name){super(m,i,name);imageWidth=230;imageHeight=223;}
    private void press(int n){if(minecraft.gameMode!=null)minecraft.gameMode.handleInventoryButtonClick(menu.containerId,n);}
    private Button button(int x,int y,int w,Component text,int n){return addRenderableWidget(Button.builder(text,b->press(n)).bounds(leftPos+x,topPos+y,w,15).build());}
    @Override protected void init(){drawnWing=menu.wing();imageWidth=drawnWing==0?230:312;super.init();previous=button(34,117,18,Component.literal("<"),0);next=button(177,117,18,Component.literal(">"),1);
        wireless=button(210,0,18,Component.literal("W"),20);wireless.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Wireless catalogue")));
        for(int i=0;i<tabs.length;i++)tabs[i]=button(9+i*26,0,24,Component.empty(),10+i);
        if(drawnWing>0){
            fold=button(287,22,18,Component.literal("x"),2);
            fold.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Fold chapter")));
        }
        utilityButtons.clear();
        var utility=Wandering.Kind.of(drawnWing);
        if(utility!=null){
            int[] actions=switch(utility){
                case REPLENISHMENT->new int[]{0,2,1,3};case COLLECTION->new int[]{1,2};case CONSTRUCTION->new int[]{1};
                case RETURN->new int[]{2};case MENDING,EQUIPMENT->new int[]{0,2};case ADMINISTRATION->new int[]{2,3,4,5};
                case CLASSIFICATION->new int[]{2,3,4};case APPRAISAL->new int[0];};
            for(int i=0;i<actions.length;i++){
                int id=actions[i];var b=new BookStyle.Tab(leftPos+233,topPos+123+i*18,70,"",0xff677457,widget->press(90+id));
                utilityButtons.put(id,addRenderableWidget(b));
            }
            if(utility==Wandering.Kind.CLASSIFICATION)for(int i=0;i<4;i++){
                int id=5+i;
                var tab=new BookStyle.Tab(leftPos+233+35*(i%2),topPos+86+17*(i/2),34,"",0xff677457,widget->press(90+id));
                utilityButtons.put(id,addRenderableWidget(tab));
            }
        }
        if(drawnWing==6){
            button(235,124,22,Component.literal("<"),50);button(279,124,22,Component.literal(">"),51);
            button(235,144,65,Component.literal("Mark here"),52);button(235,163,65,Component.literal("Travel"),53);
        }
        if(drawnWing==7){
            search=addRenderableWidget(new net.minecraft.client.gui.components.EditBox(font,leftPos+235,topPos+54,65,15,Component.literal("Search library")));
            search.setHint(Component.literal("Search"));search.setMaxLength(64);
            search.setResponder(q->net.neoforged.neoforge.network.PacketDistributor.sendToServer(new CataloguePackets.Search(menu.containerId,q)));
            button(235,130,21,Component.literal("<"),60);button(280,130,21,Component.literal(">"),61);
            button(235,152,66,Component.literal("Deposit"),62);
            openArchive=button(235,172,66,Component.literal("Enchant"),63);
        }
        if(drawnWing==8)archiveControls=new ArchiveControls(menu.archive.data,menu.containerId,leftPos,topPos,234,57,68,this::addRenderableWidget);
        if(drawnWing==2){
            for(int i=0;i<9;i++)choices[i]=button(236+20*(i%3),88+20*(i/3),19,Component.empty(),32+i);
            stoneBack=button(236,153,20,Component.literal("<"),30);stoneNext=button(277,153,20,Component.literal(">"),31);
        }
    }
    @Override protected void containerTick(){super.containerTick();if(drawnWing!=menu.wing())rebuildWidgets();}
    static void slot(GuiGraphics g,int x,int y){g.fill(x-1,y-1,x+17,y+17,0xffe8d2a8);g.fill(x-1,y-1,x+16,y+16,0xff534038);g.fill(x,y,x+16,y+16,0xff998373);}
    @Override protected void renderBg(GuiGraphics g,float tick,int mx,int my){
        g.fill(leftPos+2,topPos+15,leftPos+228,topPos+222,0xff513748);
        g.fill(leftPos+5,topPos+18,leftPos+225,topPos+219,0xffddc79f);
        if(drawnWing>0){
            g.fill(leftPos+224,topPos+18,leftPos+311,topPos+206,0xff704b44);
            g.fill(leftPos+227,topPos+20,leftPos+308,topPos+202,0xffead7ae);
            g.fill(leftPos+227,topPos+21,leftPos+230,topPos+200,0xffb89b78);
            if(drawnWing==2){int count=menu.chapters.cutter.getNumRecipes();for(int i=0;i<9;i++)choices[i].visible=menu.stonePage()*9+i<count;
                stoneBack.active=menu.stonePage()>0;stoneNext.active=(menu.stonePage()+1)*9<count;}
        }
        for(int i=0;i<menu.slots.size();i++){var s=menu.getSlot(i);if(s.isActive())slot(g,leftPos+s.x,topPos+s.y);}
        if(drawnWing==7)openArchive.visible=menu.wireless()&&menu.archiveListed();
        var utility=Wandering.Kind.of(drawnWing);
        if(utility!=null){
            var chapter=menu.chapterStack();
            for(var e:utilityButtons.entrySet()){
                int id=e.getKey();Component label;
                if(utility==Wandering.Kind.CLASSIFICATION&&id>=5){
                    label=Component.literal(Wandering.categoryName(chapter,id-5));e.getValue().active=Wandering.selection(chapter,4)!=id-5;
                }else if(id==0){
                    int limit=utility==Wandering.Kind.EQUIPMENT?2:utility==Wandering.Kind.CLASSIFICATION?4:9;
                    int selected=Wandering.selection(chapter,limit);
                    label=utility==Wandering.Kind.CLASSIFICATION?Wandering.tr("tab",Wandering.categoryName(chapter,selected)):
                        Wandering.tr(utility==Wandering.Kind.EQUIPMENT?"profile":"hotbar",selected+1);
                }else if(id==1)label=Wandering.tr(Wandering.enabled(chapter)?"active":"inactive");
                else label=Wandering.tr(utility.id()+"."+id);
                e.getValue().setMessage(label);e.getValue().setTooltip(net.minecraft.client.gui.components.Tooltip.create(label));
            }
        }
        wireless.visible=menu.wireless();previous.active=menu.page()>0;next.active=menu.page()+1<menu.pages();
        for(int i=0;i<tabs.length;i++){var s=menu.getSlot(CompendiumMenu.PAGE+i).getItem();tabs[i].visible=!s.isEmpty();
            tabs[i].setTooltip(net.minecraft.client.gui.components.Tooltip.create(s.getHoverName()));}
    }
    @Override protected void renderLabels(GuiGraphics g,int mx,int my){
        if(drawnWing>0){
            var util=Wandering.Kind.of(drawnWing);
            if(util==null)g.drawString(font,LABELS[drawnWing],234,41,0x503729,false);
            else {
                BookStyle.fit(g,Wandering.tr(util.id()),232,39,72,12,0x503729,true,false);
                var hint=Wandering.tr(util.id()+".short");
                g.drawWordWrap(font,hint,234,55,69,0x664b36);
                if(util==Wandering.Kind.REPLENISHMENT){
                    int slot=Wandering.selection(menu.chapterStack(),9);var sample=Wandering.sample(menu.chapterStack(),"Slot"+slot,minecraft.level.registryAccess());
                    if(!sample.isEmpty()){g.renderItem(sample,259,101);g.renderItemDecorations(font,sample,259,101);}
                }
            }
            if(drawnWing==1||drawnWing==3)g.drawString(font,"Result",251,drawnWing==1?120:100,0x755b43,false);
            if(drawnWing==6&&menu.travelSlot()>=0){
                var atlas=menu.getSlot(CompendiumMenu.PAGE+menu.travelSlot()).getItem();
                var stops=Atlases.tag(atlas).getList("Stops",10);int i=menu.travelPage();
                if(i>=0&&i<stops.size()){var stop=stops.getCompound(i);var pos=net.minecraft.core.BlockPos.of(stop.getLong("Pos"));
                    String dimension=stop.getString("Dimension");if(dimension.startsWith("minecraft:"))dimension=dimension.substring(10);
                    g.drawWordWrap(font,Component.literal(dimension),235,55,68,0x664b36);
                    g.drawString(font,"X "+pos.getX(),235,81,0x503729,false);g.drawString(font,"Y "+pos.getY(),235,93,0x503729,false);g.drawString(font,"Z "+pos.getZ(),235,105,0x503729,false);}
                else g.drawWordWrap(font,Component.literal("Mark this spot to add a destination."),235,58,66,0x664b36);
                g.drawString(font,"1 Gnosis",240,184,0x664b36,false);
            }
            if(drawnWing==8)archiveControls.draw(g);
            if(drawnWing==7){var page=menu.remotePage;
                for(int i=0;i<6;i++){int x=LIB_X+22*(i%3),y=LIB_Y+22*(i/3);slot(g,x,y);
                    if(page!=null&&i<page.rows().size())g.renderItem(page.rows().get(i).key().sample(),x,y);}
                if(page!=null)g.drawCenteredString(font,(page.number()+1)+"/"+page.pages(),268,120,0xff664b36);
            }
            if(drawnWing==5)g.drawWordWrap(font,Component.literal("Carried maps update while you explore."),235,61,66,0x664b36);
            if(drawnWing==2){
                var recipes=menu.chapters.cutter.getRecipes();
                for(int i=0;i<9&&menu.stonePage()*9+i<recipes.size();i++)g.renderItem(recipes.get(menu.stonePage()*9+i).value().getResultItem(minecraft.level.registryAccess()),237+20*(i%3),88+20*(i/3));
            }
        }
        g.drawString(font,title,35,24,0x4c3529,false);g.drawString(font,playerInventoryTitle,35,133,0x4c3529,false);
        g.drawCenteredString(font,(menu.page()+1)+" / "+menu.pages(),114,120,0xfff4ead8);
        for(int i=0;i<tabs.length;i++)if(tabs[i].visible)g.renderItem(menu.getSlot(CompendiumMenu.PAGE+i).getItem(),13+i*26,-1);
    }
    private static final String[] LABELS={"","Crafting","Stonecutter","Smithing","Map table","Map filling","Travel atlas","Library","Enchanting"};
    @Override protected void renderTooltip(GuiGraphics g,int mx,int my){
        super.renderTooltip(g,mx,my);
        if(drawnWing==7&&menu.remotePage!=null){int i=libraryRow(mx,my);if(i>=0&&i<menu.remotePage.rows().size()){var row=menu.remotePage.rows().get(i);g.renderTooltip(font,row.key().sample().getHoverName().copy().append(" × "+row.count()),mx,my);}}
        if(drawnWing==2){for(int i=0;i<9;i++)if(choices[i].visible&&choices[i].isHovered()){
            int ix=menu.stonePage()*9+i;var recipes=menu.chapters.cutter.getRecipes();
            if(ix<recipes.size())g.renderTooltip(font,recipes.get(ix).value().getResultItem(minecraft.level.registryAccess()),mx,my);}}
    }
    @Override public void render(GuiGraphics g,int mx,int my,float t){super.render(g,mx,my,t);renderTooltip(g,mx,my);}
}
