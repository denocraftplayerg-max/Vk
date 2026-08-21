package net.vulkanmod.config;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.vulkanmod.config.video.VideoModeSet;
import java.io.FileReader;
import java.io.IOException;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;

public class Config {
    public VideoModeSet.VideoMode videoMode = VideoModeSet.getDummy().getVideoMode();
    public int windowMode = 0;
    // Mobile-optimized defaults for Vulkan 1.1 hardware
    public int advCulling = 2;             // Normal Culling (prevents pop-in while maximizing FPS)
    public boolean indirectDraw = true;     // Reduces CPU overhead on mobile ARM processors
    public boolean uniqueOpaqueLayer = true;// Single opaque batch for 30%+ higher GPU throughput
    public boolean entityCulling = true;    // Cull block entities in non-visible chunks
    public int device = -1;                 // Auto-select best Vulkan 1.1 GPU
    public boolean useWayland = false;
    public int ambientOcclusion = 1;        // Smooth Ambient Occlusion
    public int frameQueueSize = 2;          // 2 Frame Queue (prevents touch/input latency)
    public int builderThreads = 0;          // Auto-thread count based on ARM CPU cores
    public boolean backFaceCulling = true;  // Eliminates invisible back faces to boost GPU bandwith
    public boolean textureAnimations = true;// Animated textures enabled

    public void write() {
        if (!Files.exists(CONFIG_PATH.getParent())) {
            try {
                Files.createDirectories(CONFIG_PATH);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
        try {
            Files.write(CONFIG_PATH, Collections.singleton(GSON.toJson(this)));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static Path CONFIG_PATH;
    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .excludeFieldsWithModifiers(Modifier.PRIVATE)
            .create();

    public static Config load(Path path) {
        Config config;
        Config.CONFIG_PATH = path;
        if (Files.exists(path)) {
            try (FileReader fileReader = new FileReader(path.toFile())) {
                config = GSON.fromJson(fileReader, Config.class);
            } catch (IOException exception) {
                throw new RuntimeException(exception.getMessage());
            }
        } else {
            config = new Config();
            config.write();
        }
        return config;
    }
}