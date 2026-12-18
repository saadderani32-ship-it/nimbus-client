package dev.nimbus;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.nimbus.module.Module;
import dev.nimbus.module.ModuleManager;
import dev.nimbus.setting.Setting;
import net.fabricmc.loader.api.FabricLoader;

/** Atomic config storage plus three user-managed module-setting snapshots. */
public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private Config() {}
    private static Path file() {return FabricLoader.getInstance().getConfigDir().resolve("nimbus.json");}
    private static Path preset(int index){
        if(index<0||index>=3)throw new IllegalArgumentException("Invalid preset index");
        return file().getParent().resolve("nimbus-presets").resolve("preset-"+(index+1)+".json");
    }
    private static JsonObject capture(){
        JsonObject root=new JsonObject();
        for(Module m:ModuleManager.all()){
            JsonObject mo=new JsonObject();
            mo.addProperty("enabled",m.persistEnabled&&m.isEnabled());
            JsonObject so=new JsonObject();
            for(Setting s:m.settings)s.save(so);
            mo.add("settings",so);root.add(m.name,mo);
        }
        return root;
    }
    private static void write(Path path,JsonObject root)throws IOException{
        Files.createDirectories(path.getParent());
        Path temp=path.resolveSibling(path.getFileName()+".tmp");
        Files.writeString(temp,GSON.toJson(root));
        try{Files.move(temp,path,java.nio.file.StandardCopyOption.REPLACE_EXISTING,java.nio.file.StandardCopyOption.ATOMIC_MOVE);}
        catch(java.nio.file.AtomicMoveNotSupportedException e){Files.move(temp,path,java.nio.file.StandardCopyOption.REPLACE_EXISTING);}
    }
    private static void apply(JsonObject root){
        for(Module m:ModuleManager.all()){
            if(!root.has(m.name)||!root.get(m.name).isJsonObject())continue;
            JsonObject mo=root.getAsJsonObject(m.name);
            if(mo.has("settings")&&mo.get("settings").isJsonObject()){
                JsonObject values=mo.getAsJsonObject("settings");
                for(Setting s:m.settings)s.load(values);
            }
            if(m.toggleable&&m.persistEnabled&&mo.has("enabled"))m.setEnabled(mo.get("enabled").getAsBoolean());
        }
    }
    public static void save(){try{write(file(),capture());}catch(IOException e){NimbusClient.LOGGER.warn("Could not save config",e);}}
    public static void load(){
        if(!Files.exists(file()))return;
        try{apply(JsonParser.parseString(Files.readString(file())).getAsJsonObject());}
        catch(Exception e){NimbusClient.LOGGER.warn("Could not read config",e);}
    }
    public static String savePreset(int i){
        try{write(preset(i),capture());return "Saved preset "+(i+1);}
        catch(Exception e){return "Could not save preset";}
    }
    public static String loadPreset(int i){
        try{
            Path p=preset(i);
            if(!Files.exists(p))return "This slot is empty";
            apply(JsonParser.parseString(Files.readString(p)).getAsJsonObject());
            save();
            return "Loaded preset "+(i+1);
        }catch(Exception e){return "Could not load preset";}
    }
}
