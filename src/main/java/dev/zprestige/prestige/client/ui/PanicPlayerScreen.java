package dev.zprestige.prestige.client.ui;

import dev.zprestige.prestige.client.Prestige;
import dev.zprestige.prestige.client.module.impl.misc.Panic;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import java.util.*;

/** Uses the same complete server profile list and social colors as Friends. */
public final class PanicPlayerScreen extends Screen {
    private final Screen parent;
    private final Panic panic;
    private TextFieldWidget search;
    private int left,panelWidth,listTop,listBottom,scroll;
    private List<String> rows=List.of();

    public PanicPlayerScreen(Screen parent,Panic panic){
        super(Text.literal("Panic - Select Player"));this.parent=parent;this.panic=panic;
    }
    @Override protected void init(){
        String query=search==null?"":search.getText();
        panelWidth=Math.min(400,width-24);left=(width-panelWidth)/2;
        listTop=76;listBottom=height-60;
        search=addDrawableChild(new TextFieldWidget(textRenderer,left+8,43,panelWidth-16,20,Text.literal("Search players")));
        search.setMaxLength(16);search.setPlaceholder(Text.literal("Search players..."));
        search.setText(query);search.setChangedListener(value->scroll=0);setInitialFocus(search);
        addDrawableChild(ButtonWidget.builder(Text.literal("Clear selection"),button->{panic.selectPlayer(null);close();})
                .dimensions(left,height-33,panelWidth/2-4,20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"),button->close())
                .dimensions(left+panelWidth/2+4,height-33,panelWidth/2-4,20).build());
    }
    private void updateRows(){
        Set<String> names=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        if(client.getNetworkHandler()!=null)for(var entry:client.getNetworkHandler().getPlayerList())names.add(entry.getProfile().getName());
        if(client.world!=null)for(var player:client.world.getPlayers())names.add(player.getGameProfile().getName());
        if(client.player!=null)names.remove(client.player.getGameProfile().getName());
        String query=search.getText().toLowerCase(Locale.ROOT);
        rows=names.stream().filter(name->name.toLowerCase(Locale.ROOT).contains(query)).toList();
        scroll=Math.max(0,Math.min(scroll,Math.max(0,rows.size()-capacity())));
    }
    private int capacity(){return Math.max(1,(listBottom-listTop)/22);}
    @Override public void render(DrawContext context,int mouseX,int mouseY,float delta){
        updateRows();
        context.fill(left-5,15,left+panelWidth+5,height-15,0xD9131720);
        context.drawCenteredTextWithShadow(textRenderer,title,width/2,24,0xFFFFFFFF);
        context.enableScissor(left,listTop,left+panelWidth,listBottom);
        for(int i=scroll;i<Math.min(rows.size(),scroll+capacity());i++){
            String name=rows.get(i);int y=listTop+(i-scroll)*22;
            boolean selected=name.equalsIgnoreCase(panic.selectedPlayer.getObject());
            boolean hover=mouseX>=left&&mouseX<left+panelWidth&&mouseY>=y&&mouseY<y+21;
            context.fill(left,y,left+panelWidth,y+21,selected?0xC02D664D:hover?0xC0373E4E:0x70303843);
            int color=Prestige.Companion.getSocialsManager().getColor(name).getRGB()|0xFF000000;
            context.drawTextWithShadow(textRenderer,name,left+8,y+6,color);
            if(selected)context.drawTextWithShadow(textRenderer,"Selected",left+panelWidth-58,y+6,0xFF92FFBD);
        }
        if(rows.isEmpty())context.drawCenteredTextWithShadow(textRenderer,"No matching players",width/2,listTop+8,0xFFB7BDCA);
        context.disableScissor();
        String selected=panic.selectedPlayer.getObject();
        context.drawTextWithShadow(textRenderer,textRenderer.trimToWidth("Selected: "+selected,panelWidth),left,height-51,0xFFCFD6E3);
        super.render(context,mouseX,mouseY,delta);
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button==0&&x>=left&&x<left+panelWidth&&y>=listTop&&y<listBottom){
            updateRows();int index=scroll+(int)((y-listTop)/22);
            if(index<rows.size()&&index<scroll+capacity()){panic.selectPlayer(rows.get(index));close();return true;}
        }
        return super.mouseClicked(x,y,button);
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
        if(y>=listTop&&y<listBottom){scroll-=(int)Math.signum(vertical)*3;updateRows();return true;}
        return super.mouseScrolled(x,y,horizontal,vertical);
    }
    @Override public void close(){client.setScreen(parent);}
    @Override public boolean shouldPause(){return false;}
    @Override public void renderBackground(DrawContext context,int mouseX,int mouseY,float delta){}
}
