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
    private int age=0,previous=-10000;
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
        // Stage each angle long enough for the client and the server to agree on the camera position.
        switch(t) {
            case 46 -> camera(l, -3.50,68.62,3.54, -1.5,68.0,.50);
            case 59 -> camera(l, 4.65,68.58,3.48, 2.50,68.05,.50);
            case 74 -> camera(l, .50,67.56,7.53, .50,67.0,.50);
            case 120 -> camera(l, .48,67.30,3.25, -1.50,67.98,.50);
            case 132 -> camera(l, .10,67.26,3.37, 2.50,67.98,.50);
            case 143 -> camera(l, 3.64,68.64,7.10, .72,66.94,.50);
            case 155 -> camera(l, .50,67.57,7.57, .50,67.0,.50);
            case 171 -> camera(l, 4.96,68.25,3.23, 2.50,68.0,.50);
            case 185 -> camera(l, .65,69.57,3.54, 2.50,68.12,.50);
            case 196 -> camera(l, -1.98,68.85,7.11, .38,67.03,.50);
            case 217 -> camera(l, .50,67.56,7.53, .50,67.0,.50);
            case 231 -> camera(l, 1.26,68.90,3.17, -1.50,68.03,.50);
        }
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
            GalleryFarm.build(l);
            BeltStage.setup(l);
            camera(l,2.85,68.16,23.72,.88,66.94,16.5);
        }
        if(t==290)BeltStage.place(l);
        if(t==308||t==458)BeltStage.start(l);
        switch(t) {
            case 366 -> camera(l,-2.62,69.70,22.64,.52,66.88,16.5);
            case 384 -> camera(l, 3.90,69.82,21.21, .74,66.86,16.5);
            case 407 -> camera(l, 3.30,67.62,23.06, .94,66.97,16.5);
            case 474 -> camera(l, -.92,68.76,23.12, .73,66.97,16.5);
            case 511 -> camera(l, 3.02,68.00,23.33, .85,66.99,16.5);
            case 526 -> camera(l, 4.36,69.13,22.65, 1.18,67.01,16.5);
            case 542 -> camera(l, 3.12,67.37,18.78, .50,68.02,16.5);
        }
        if(t>=291 && t<570) {
            if(t>309 && BeltStage.emitterActive(l))seenBelt=true;
            String info=BeltStage.status(l);
            if(!info.equals(previousInfo)||t%40==0)note("belt "+t+" "+info);
            previousInfo=info;
        }
        if(t==570){
            boolean wheat=BeltStage.done(l);
            note("pair="+completedPair+" both beams="+seenPair+" wheat="+wheat+" belt beam="+seenBelt);
            if(completedPair && seenPair && wheat && seenBelt) {
                try {Files.writeString(output.resolve("complete.txt"),"Both Depot outputs and the belt recipe verified.");}
                catch(IOException e){ throw new RuntimeException(e); }
            }
            LensGallery.build(l);
            camera(l,.50,67.0,42.40,.50,67.0,36.98);
        }
        if(t==604)camera(l,.50,67.0,41.94,.50,67.0,36.98);
        if(t==617)camera(l,-1.30,67.51,42.52,.68,67.0,36.98);
        if(t==639)finish=true;
        tick=t;
    }

    private static void camera(ServerLevel l,double x,double eye,double z,double targetX,double targetY,double targetZ) {
        double dx=x-targetX, dz=z-targetZ;
        float yaw=(float)Math.toDegrees(Math.atan2(dx,-dz));
        float pitch=(float)Math.toDegrees(Math.atan2(eye-targetY,Math.hypot(dx,dz)));
        l.getServer().getPlayerList().getPlayers().getFirst().teleportTo(l,x,eye-1.62,z,yaw,pitch);
    }

    private static final int[] SHOTS={56,69,82,112,118,127,131,140,151,154,162,166,179,183,193,205,214,226,242,
        330,357,362,376,381,394,400,418,444,488,505,508,519,523,536,540,554,600,614,631};

    @SubscribeEvent
    public void frame(RenderFrameEvent.Post event) throws IOException {
        int now=tick;
        if(now==previous||now<0||finish)return;
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.player==null||mc.getOverlay()!=null||mc.screen!=null)return;
        int last=previous;
        previous=now;
        for(int target: SHOTS) {
            if(target>last && target<=now) {
                String name=String.format(Locale.ROOT,"scene-%03d.png",now);
                try(var img=Screenshot.takeScreenshot(mc.getMainRenderTarget())){img.writeToFile(output.resolve(name));}
                note("frame "+name+" "+mc.level.getGameTime());
                return;
            }
        }
    }
}
