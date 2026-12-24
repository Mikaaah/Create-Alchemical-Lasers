package nl.mikaaah.demo;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.io.IOException;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@Mod("laserpreview")
public final class VisualDemo {
    private final Path output=Path.of("frames");
    private int age=0,previous=-10000,recorded=0;
    private boolean opening, started, seenPair, seenBelt, completedPair;
    private volatile int tick=-200;
    private volatile boolean finish;
    private String previousInfo="";
    public VisualDemo() {
        if (Boolean.getBoolean("lasers.preview")) NeoForge.EVENT_BUS.register(this);
    }

    private void note(String s) {
        System.out.println("LASER_DEMO "+s);
        try { Files.writeString(output.resolve("events.txt"),s+System.lineSeparator(),StandardOpenOption.CREATE,StandardOpenOption.APPEND); }
        catch (IOException e) {throw new RuntimeException(e);}
    }

    @SubscribeEvent
    public void client(ClientTickEvent.Post event) throws IOException {
        var mc=Minecraft.getInstance();
        if (finish) { mc.stop(); return; }
        if (++age%160==0) {
            System.out.println("LASER_DEMO wait "+age+" "+mc.screen+" "+tick);
            if (tick<0 && age%480==0) {
                Files.createDirectories(output);
                try(var img=Screenshot.takeScreenshot(mc.getMainRenderTarget())) {img.writeToFile(output.resolve("diagnostic.png"));}
            }
        }
        if (!opening && mc.screen instanceof TitleScreen && mc.getOverlay()==null) {
            opening=true;
            Files.createDirectories(output);
            mc.options.pauseOnLostFocus=false;
            mc.options.fov().set(40);
            mc.options.fovEffectScale().set(0.0);
            mc.options.hideGui=true;
            GameRules rules=new GameRules();
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false,null);
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false,null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false,null);
            rules.getRule(GameRules.RULE_ANNOUNCE_ADVANCEMENTS).set(false,null);
            var settings=new LevelSettings("Optical test",GameType.CREATIVE,false,Difficulty.PEACEFUL,true,rules,WorldDataConfiguration.DEFAULT);
            note("Opening fresh flat world");
            mc.createWorldOpenFlows().createFreshLevel("Optics",settings,new WorldOptions(223L,false,false),
                regs -> regs.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(),mc.screen);
            return;
        }
        if (!started && opening && mc.level!=null && mc.player!=null && mc.screen==null && mc.getOverlay()==null && mc.getSingleplayerServer()!=null) {
            started=true;
            var server=mc.getSingleplayerServer();
            server.execute(()->{
                var level=server.overworld();
                var player=server.getPlayerList().getPlayers().getFirst();
                level.setDayTime(6000);
                level.setWeatherParameters(100000,0,false,false);
                player.setGameMode(GameType.SPECTATOR);
                player.teleportTo(level,0.5,65.94,7.53,180,4.7f);
                Workshop.build(level,0);
                LasersStage.setup(level);
                note("Workshop ready");
                tick=-90;
            });
        }
    }

    @SubscribeEvent
    public void server(ServerTickEvent.Post event) {
        if(tick< -90||finish)return;
        var server=event.getServer();
        var l=server.overworld();
        int t=tick+1;
        if(t==-30) server.tickRateManager().setTickRate(6.0f);
        if(t==18)LasersStage.placeEmitter(l);
        if(t==39)LasersStage.placeAugmenter(l);
        if(t==60)LasersStage.loadLenses(l);
        if(t==84)LasersStage.start(l);
        if(t>=0 && t<=252) {
            if(t>84 && LasersStage.emitterActive(l) && LasersStage.augmenterActive(l))seenPair=true;
            String info=LasersStage.status(l);
            if(!info.equals(previousInfo)||t%40==0)note("pair "+t+" "+info);
            previousInfo=info;
            if(t==250) {
                completedPair=LasersStage.done(l);
                note("outputs verified="+completedPair+" simultaneous="+seenPair);
            }
        }
        if(t==254){
            Workshop.build(l,16);
            BeltStage.setup(l);
            server.getPlayerList().getPlayers().getFirst().teleportTo(l,2.85,66.54,23.72,164.5f,9.2f);
        }
        if(t==309)BeltStage.place(l);
        if(t==342)BeltStage.start(l);
        if(t>=292) {
            if(t>342 && BeltStage.emitterActive(l))seenBelt=true;
            String info=BeltStage.status(l);
            if(!info.equals(previousInfo)||t%40==0)note("belt "+(t-292)+" "+info);
            previousInfo=info;
        }
        if(t==540) {
            boolean wheat=BeltStage.done(l);
            note("pair="+completedPair+" both beams="+seenPair+" wheat="+wheat+" belt beam="+seenBelt);
            if(completedPair && seenPair && wheat && seenBelt) {
                try {Files.writeString(output.resolve("complete.txt"),"Both Depot outputs and the belt recipe verified.");}
                catch(IOException e){ throw new RuntimeException(e); }
            }
            finish=true;
        }
        tick=t;
    }

    @SubscribeEvent
    public void frame(RenderFrameEvent.Post event) throws IOException {
        int now=tick;
        if(now==previous||now<0||now>251 && now<292||finish)return;
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.player==null||mc.getOverlay()!=null||mc.screen!=null)return;
        boolean second=now>=292;
        if(second && previous<292)recorded=0;
        var name=String.format(Locale.ROOT,"%s-%04d.png",second?"belt":"pair",recorded++);
        try(var img=Screenshot.takeScreenshot(mc.getMainRenderTarget())){img.writeToFile(output.resolve(name));}
        Files.writeString(output.resolve("timestamps.txt"),name+" "+now+" "+mc.level.getGameTime()+System.lineSeparator(),StandardOpenOption.CREATE,StandardOpenOption.APPEND);
        previous=now;
    }
}
