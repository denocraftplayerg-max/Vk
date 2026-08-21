package net.vulkanmod.vulkan;
import net.vulkanmod.vulkan.device.Device;
import net.vulkanmod.vulkan.device.DeviceManager;
import net.vulkanmod.vulkan.framebuffer.SwapChain;
import net.vulkanmod.vulkan.memory.MemoryManager;
import net.vulkanmod.vulkan.memory.MemoryTypes;
import net.vulkanmod.vulkan.memory.buffer.StagingBuffer;
import net.vulkanmod.vulkan.memory.buffer.StagingBuffers;
import net.vulkanmod.vulkan.queue.Queue;
import net.vulkanmod.vulkan.shader.Pipeline;
import net.vulkanmod.vulkan.texture.SamplerManager;
import net.vulkanmod.vulkan.util.VkResult;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.vma.VmaAllocatorCreateInfo;
import org.lwjgl.util.vma.VmaVulkanFunctions;
import org.lwjgl.vulkan.*;
import java.nio.IntBuffer;
import java.nio.LongBuffer;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import static java.util.stream.Collectors.toSet;
import static net.vulkanmod.vulkan.queue.Queue.getQueueFamilies;
import static net.vulkanmod.vulkan.util.VUtil.asPointerBuffer;
import static org.lwjgl.glfw.GLFWVulkan.glfwCreateWindowSurface;
import static org.lwjgl.glfw.GLFWVulkan.glfwGetRequiredInstanceExtensions;
import static org.lwjgl.system.MemoryStack.*;
import static org.lwjgl.system.MemoryUtil.NULL;
import static org.lwjgl.util.vma.Vma.vmaCreateAllocator;
import static org.lwjgl.util.vma.Vma.vmaDestroyAllocator;
import static org.lwjgl.vulkan.EXTDebugUtils.*;
import static org.lwjgl.vulkan.KHRSwapchain.VK_KHR_SWAPCHAIN_EXTENSION_NAME;
import static org.lwjgl.vulkan.VK10.*;
import static org.lwjgl.vulkan.VK11.VK_API_VERSION_1_1;

public class Vulkan {
    public static final boolean ENABLE_VALIDATION_LAYERS = false;
    // CRITICAL MOBILE FIX: Force Vulkan 1.1 VkRenderPass/VkFramebuffer path
    // Dynamic rendering (Vulkan 1.3) is FALSE on mobile drivers (Adreno/Mali 1.1)
    public static final boolean DYNAMIC_RENDERING = false;
    public static final Set<String> VALIDATION_LAYERS = null;
    public static final Set<String> REQUIRED_EXTENSION = getRequiredExtensionSet();

    private static Set<String> getRequiredExtensionSet() {
        return new HashSet<>(List.of(VK_KHR_SWAPCHAIN_EXTENSION_NAME));
    }

    public static VkDevice getVkDevice() { return DeviceManager.vkDevice; }
    public static long getAllocator() { return allocator; }
    public static long window;
    private static VkInstance instance;
    private static long debugMessenger;
    private static long surface;
    private static long commandPool;
    private static long allocator;
    private static final StagingBuffers stagingBuffers = new StagingBuffers();
    public static boolean use24BitsDepthFormat = true;
    private static int DEFAULT_DEPTH_FORMAT = 0;

    public static void initVulkan(long window) {
        createInstance();
        setupDebugMessenger();
        createSurface(window);
        DeviceManager.init(instance);
        createVma();
        MemoryTypes.createMemoryTypes();
        createCommandPool();
        setupDepthFormat();
    }

    static void createStagingBuffers() { stagingBuffers.updateFrameCount(Renderer.getFramesNum()); }
    static void setupDepthFormat() { DEFAULT_DEPTH_FORMAT = DeviceManager.findDepthFormat(use24BitsDepthFormat); }
    public static void waitIdle() { if (DeviceManager.vkDevice != null) vkDeviceWaitIdle(DeviceManager.vkDevice); }
    
    public static void cleanUp() {
        if (DeviceManager.vkDevice == null) return;
        vkDeviceWaitIdle(DeviceManager.vkDevice);
        vkDestroyCommandPool(DeviceManager.vkDevice, commandPool, null);
        Pipeline.destroyPipelineCache();
        Renderer.getInstance().cleanUpResources();
        freeStagingBuffers();
        try { MemoryManager.getInstance().freeAllBuffers(); } catch (Exception e) { e.printStackTrace(); }
        vmaDestroyAllocator(allocator);
        SamplerManager.cleanUp();
        DeviceManager.destroy();
        KHRSurface.vkDestroySurfaceKHR(instance, surface, null);
        vkDestroyInstance(instance, null);
    }
    
    private static void freeStagingBuffers() { stagingBuffers.free(); }
    
    private static void createInstance() {
        try (MemoryStack stack = stackPush()) {
            VkApplicationInfo appInfo = VkApplicationInfo.calloc(stack);
            appInfo.sType(VK_STRUCTURE_TYPE_APPLICATION_INFO);
            appInfo.pApplicationName(stack.UTF8Safe("VulkanMod-1.21.11-Mobile"));
            appInfo.applicationVersion(VK_MAKE_VERSION(1, 0, 0));
            appInfo.pEngineName(stack.UTF8Safe("VulkanMod Engine"));
            appInfo.engineVersion(VK_MAKE_VERSION(1, 0, 0));
            // STRICT VULKAN 1.1 HEADER TARGET
            appInfo.apiVersion(VK_API_VERSION_1_1);
            
            VkInstanceCreateInfo createInfo = VkInstanceCreateInfo.calloc(stack);
            createInfo.sType(VK_STRUCTURE_TYPE_INSTANCE_CREATE_INFO);
            createInfo.pApplicationInfo(appInfo);
            createInfo.ppEnabledExtensionNames(glfwGetRequiredInstanceExtensions());
            
            PointerBuffer instancePtr = stack.mallocPointer(1);
            int result = vkCreateInstance(createInfo, null, instancePtr);
            checkResult(result, "Failed to create Vulkan 1.1 instance");
            instance = new VkInstance(instancePtr.get(0), createInfo);
        }
    }
    
    private static void setupDebugMessenger() {}

    public static class Debug {
        public static void setDebugLabel(MemoryStack stack, int objectType, long handle, String label) {}
        public static void pushDebugSection(VkCommandBuffer commandBuffer, String s) {}
        public static void popDebugSection(VkCommandBuffer commandBuffer) {}
    }
    
    private static void createSurface(long handle) {
        window = handle;
        try (MemoryStack stack = stackPush()) {
            LongBuffer pSurface = stack.longs(VK_NULL_HANDLE);
            checkResult(glfwCreateWindowSurface(instance, window, null, pSurface), "Failed to create window surface");
            surface = pSurface.get(0);
        }
    }
    
    private static void createVma() {
        try (MemoryStack stack = stackPush()) {
            VmaVulkanFunctions vulkanFunctions = VmaVulkanFunctions.calloc(stack);
            vulkanFunctions.set(instance, DeviceManager.vkDevice);
            VmaAllocatorCreateInfo allocatorCreateInfo = VmaAllocatorCreateInfo.calloc(stack);
            allocatorCreateInfo.physicalDevice(DeviceManager.physicalDevice);
            allocatorCreateInfo.device(DeviceManager.vkDevice);
            allocatorCreateInfo.pVulkanFunctions(vulkanFunctions);
            allocatorCreateInfo.instance(instance);
            allocatorCreateInfo.vulkanApiVersion(VK_API_VERSION_1_1);
            PointerBuffer pAllocator = stack.pointers(VK_NULL_HANDLE);
            checkResult(vmaCreateAllocator(allocatorCreateInfo, pAllocator), "Failed to create VMA Allocator");
            allocator = pAllocator.get(0);
        }
    }
    
    private static void createCommandPool() {
        try (MemoryStack stack = stackPush()) {
            Queue.QueueFamilyIndices queueFamilyIndices = getQueueFamilies();
            VkCommandPoolCreateInfo poolInfo = VkCommandPoolCreateInfo.calloc(stack);
            poolInfo.sType(VK_STRUCTURE_TYPE_COMMAND_POOL_CREATE_INFO);
            poolInfo.queueFamilyIndex(queueFamilyIndices.graphicsFamily);
            poolInfo.flags(VK_COMMAND_POOL_CREATE_RESET_COMMAND_BUFFER_BIT);
            LongBuffer pCommandPool = stack.mallocLong(1);
            checkResult(vkCreateCommandPool(DeviceManager.vkDevice, poolInfo, null, pCommandPool), "Failed to create command pool");
            commandPool = pCommandPool.get(0);
        }
    }
    
    public static void checkResult(int result, String errorMessage) {
        if (result != VK_SUCCESS) {
            throw new RuntimeException(String.format("%s: %s", errorMessage, VkResult.decode(result)));
        }
    }
    
    public static void setVsync(boolean b) {
        SwapChain swapChain = Renderer.getInstance().getSwapChain();
        if (swapChain.isVsync() != b) {
            Renderer.scheduleSwapChainUpdate();
            swapChain.setVsync(b);
        }
    }
    
    public static int getDefaultDepthFormat() { return DEFAULT_DEPTH_FORMAT; }
    public static long getSurface() { return surface; }
    public static long getCommandPool() { return commandPool; }
    public static StagingBuffer getStagingBuffer() { return stagingBuffers.getStagingBuffer(); }
    public static StagingBuffers getStagingBuffers() { return stagingBuffers; }
    public static Device getDevice() { return DeviceManager.device; }
}