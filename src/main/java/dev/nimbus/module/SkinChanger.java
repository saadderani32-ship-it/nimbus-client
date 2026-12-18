package dev.nimbus.module;

import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import com.mojang.blaze3d.platform.NativeImage;
import dev.nimbus.NimbusClient;
import dev.nimbus.setting.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

public final class SkinChanger extends Module {
    public static SkinChanger INSTANCE;
    private static final Identifier TEXTURE=Identifier.fromNamespaceAndPath("nimbus","custom_skin");
    public final ModeSetting mode, model;
    public final NumberSetting interval;
    private record Skin(Path path, String name, BufferedImage preview) {}
    private final List<Skin> library=new ArrayList<>();
    private final Set<String> excluded=new HashSet<>();
    private final Random random=new Random();
    private int selection;
    private Skin current;
    private boolean textureReady, initialized;
    private long nextSwitch;
    private String status="Drop 64 x 64 PNG skins here";
    public SkinChanger(){
        super("Skin Changer","Import local PNG skins and rotate them automatically.",Category.PLAYER);
        INSTANCE=this;
        group("Rotation");
        mode=add(new ModeSetting("Mode","Random","Single","Sequential","Random"));
        model=add(new ModeSetting("Model","Classic","Classic","Slim"));
        interval=add(new NumberSetting("Switch Interval",5,1,300,1," sec"));
        interval.visibleWhen(()->!mode.is("Single"));
    }
    public Path folder(){return FabricLoader.getInstance().getConfigDir().resolve("nimbus-skins");}
    private Path stateFile(){return folder().resolve("selection.properties");}
    public void ensureLibrary(){if(!initialized)reload();}
    private Skin selected(){return library.isEmpty()?null:library.get(Math.min(selection,library.size()-1));}
    public int count(){return library.size();}
    public int included(){return (int)library.stream().filter(s->!excluded.contains(s.name)).count();}
    public String selectedName(){Skin s=selected();return s==null?"No skins imported":s.name;}
    public BufferedImage preview(){Skin s=selected();return s==null?null:s.preview;}
    public String currentName(){return current==null?"Original":current.name;}
    public String status(){return status;}
    public boolean selectedIncluded(){Skin s=selected();return s!=null&&!excluded.contains(s.name);}
    public void browse(int direction){if(!library.isEmpty()){selection=Math.floorMod(selection+direction,library.size());saveSelection();if(mode.is("Single"))nextSwitch=0;}}
    public void toggleSelected(){
        Skin s=selected();if(s==null)return;
        if(!excluded.remove(s.name))excluded.add(s.name);
        saveSelection();
        if(current==s&&excluded.contains(s.name))nextSwitch=0;
    }
    private void saveSelection(){
        try{
            Files.createDirectories(folder());
            Properties p=new Properties();
            p.setProperty("selected",selectedName());
            for(String name:excluded)p.setProperty("exclude."+name,"true");
            try(var w=Files.newBufferedWriter(stateFile())){p.store(w,"Nimbus skin library");}
        }catch(IOException e){NimbusClient.LOGGER.warn("Could not save skin selection",e);}
    }
    private static BufferedImage readSkin(Path p)throws IOException{
        if(!Files.isRegularFile(p)||Files.size(p)>2_000_000||!p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png"))return null;
        try(var stream=ImageIO.createImageInputStream(p.toFile())){
            if(stream==null)return null;
            var readers=ImageIO.getImageReaders(stream);
            if(!readers.hasNext())return null;
            var reader=readers.next();
            try{
                reader.setInput(stream);
                if(!reader.getFormatName().equalsIgnoreCase("png")||reader.getWidth(0)!=64||reader.getHeight(0)!=64)return null;
                return reader.read(0);
            }finally{reader.dispose();}
        }
    }
    public void reload(){
        String prior=selectedName();
        try{
            Files.createDirectories(folder());
            if(!initialized&&Files.isRegularFile(stateFile())){
                Properties p=new Properties();
                try(var r=Files.newBufferedReader(stateFile())){p.load(r);}
                prior=p.getProperty("selected",prior);
                for(String key:p.stringPropertyNames())if(key.startsWith("exclude.")&&Boolean.parseBoolean(p.getProperty(key)))excluded.add(key.substring(8));
            }
            initialized=true;library.clear();
            try(var paths=Files.list(folder())){
                for(Path p:paths.sorted().toList()){
                    try{BufferedImage img=readSkin(p);if(img!=null)library.add(new Skin(p,p.getFileName().toString(),img));}
                    catch(IOException|RuntimeException ignored){}
                }
            }
            selection=0;
            for(int i=0;i<library.size();i++)if(library.get(i).name.equals(prior)){selection=i;break;}
            nextSwitch=0; current=null;
            status=library.size()+" skins loaded";
        }catch(IOException e){status="Could not open skin folder";NimbusClient.LOGGER.warn(status,e);}
    }
    public void importFiles(List<Path> files){
        int n=0;
        try{
            Files.createDirectories(folder());
            for(Path p:files){
                try{
                    if(readSkin(p)==null)continue;
                    String name=p.getFileName().toString();
                    Path target=folder().resolve(name);
                    if(Files.exists(target)&&Files.isSameFile(p,target)){n++;continue;}
                    int i=2;
                    while(Files.exists(target))target=folder().resolve(name.substring(0,name.length()-4)+"-"+(i++)+".png");
                    Files.copy(p,target);
                    n++;
                }catch(IOException|RuntimeException ignored){}
            }
        }catch(IOException ignored){}
        reload();status=n+" imported; use 64 x 64 PNG files";
    }
    public void openFolder(){
        ensureLibrary();
        net.minecraft.util.Util.getPlatform().openPath(folder());
    }
    @Override public void onEnable(){nextSwitch=0;}
    @Override public void onDisable(){release(Minecraft.getInstance());current=null;}
    private void release(Minecraft mc){
        if(textureReady){mc.getTextureManager().release(TEXTURE);textureReady=false;}
    }
    @Override public void onTick(Minecraft mc){
        if(mc.player==null||mc.level==null){release(mc);current=null;nextSwitch=0;return;}
        ensureLibrary();
        List<Skin> eligible=library.stream().filter(s->!excluded.contains(s.name)).toList();
        if(eligible.isEmpty()){release(mc);current=null;return;}
        long now=System.currentTimeMillis();
        if(mode.is("Single")){
            Skin desired=selectedIncluded()?selected():eligible.get(0);
            if(current!=desired||!textureReady){apply(mc,desired);}
            return;
        }
        if(current!=null&&eligible.contains(current)&&textureReady&&now<nextSwitch)return;
        int i=eligible.indexOf(current);
        Skin next;
        if(mode.is("Sequential"))next=eligible.get((i+1)%eligible.size());
        else if(eligible.size()==1)next=eligible.get(0);
        else {int j=random.nextInt(eligible.size()-(i>=0?1:0));if(i>=0&&j>=i)j++;next=eligible.get(j);}
        if(next!=current||!textureReady)apply(mc,next);
        nextSwitch=now+interval.getInt()*1000L;
    }
    private void apply(Minecraft mc,Skin next){
        NativeImage image=null;
        try(var in=Files.newInputStream(next.path)){
            image=NativeImage.read(in);
            if(image.getWidth()!=64||image.getHeight()!=64){image.close();return;}
            release(mc);
            DynamicTexture texture=new DynamicTexture(()->"Nimbus skin",image);
            image=null;
            mc.getTextureManager().register(TEXTURE,texture);
            textureReady=true;current=next;
        }catch(Exception e){
            if(image!=null)image.close();
            status="Could not load "+next.name;NimbusClient.LOGGER.warn(status,e);current=null;
        }
    }
    public PlayerSkin override(PlayerSkin original){
        if(!isEnabled()||!textureReady||original==null)return original;
        return new PlayerSkin(new ClientAsset.ResourceTexture(TEXTURE,TEXTURE),original.cape(),original.elytra(),
                model.is("Slim")?PlayerModelType.SLIM:PlayerModelType.WIDE,false);
    }
}
