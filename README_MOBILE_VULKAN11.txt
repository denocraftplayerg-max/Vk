====================================================================
VulkanMod 1.21.11 - Patch Especial de Compatibilidade Vulkan 1.1 M
====================================================================
Este pacote contém o código-fonte Java e Shaders GLSL otimizados 
para dispositivos móveis (PojavLauncher, Qualcomm Adreno, ARM Mali, 
PowerVR, MediaTek) rodando Minecraft 1.21.11 com hardware Vulkan 1.1 Puro.

Melhorias Aplicadas:
- Vulkan API Target: Forçado para VK_API_VERSION_1_1 (Zero crash de vkCreateInstance).
- Desativado DYNAMIC_RENDERING (Vulkan 1.3): Usando VkRenderPass e VkFramebuffer compatíveis.
- Correção de Texturas: Conversão automática RGBA/BGRA no VulkanImage e VkGlTexture (corrige GUIs).
- Correção de Renderização do Terreno: Formato de profundidade fallback automatizado (VK_FORMAT_D32_SFLOAT).
- Correção de Faces Invisíveis: Alpha cutout manual exigido (discard em terrain.fsh).
- Baixo consumo de RAM e Input Lag reduzido (Queue = 2).

Como compilar:
Use o Gradle / Fabric Loom padrão com Minecraft 1.21.11.