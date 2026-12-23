# What changed in which Minecraft version

| Boundary | Main API change |
|----------|-----------------|
| `1.17` | Shader pipeline (`ShaderInstance`, `drawWithShader`), vertex arrays; before it the fixed pipeline |
| `1.18` | `renderSky` takes a `Camera`; Forge `fmllegacy`/`fmlclient` packages renamed; SLF4J logging |
| `1.19` | `OptionInstance`, `Component.literal`, `ConfigScreenHandler` |
| `1.19.3` | `SpriteContents`, `SpriteLoader`; JOML replaces `com.mojang.math` |
| `1.20` | `GuiGraphics` |
| `1.20.2` | `mouseScrolled` with 4 numbers; `Screen.render` draws the background; `PlayerSkin` |
| `1.20.3` | `renderSectionLayer` with a `PoseStack` |
| `1.20.5` | `renderSectionLayer` with two matrices; `Gui.renderTitle` and `renderOverlayMessage`; MixinExtras on all loaders; `DyedItemColor` |
| `1.21` | `MeshData`, `ResourceLocation.fromNamespaceAndPath`, `DeltaTracker` |
| `1.21.2` | `SkyRenderer`, frame graph, `CloudRenderer`, static `computeFogColor`, `EquipmentLayerRenderer` |
| `1.21.4` | `TextureContents.load`, `ReloadableTexture`; no `SimpleTexture.doLoad` or `HttpTexture`; `EquipmentClientInfo` |
| `1.21.5` | `GpuDevice`, `RenderPass`, `RenderPipeline`; no `VertexBuffer` |
| `1.21.6` | `GpuTextureView`, `fog.FogRenderer`, `Lighting.setupFor`, uniform buffers |
| `1.21.9` | Input event objects (`KeyEvent`, `MouseButtonEvent`), `extractShadow` |
| `1.21.10` | `writeToTexture` with a `ByteBuffer`; `grabOrReleaseMouse` takes a `Window` |
| `1.21.11` | `Identifier`, `GpuSampler`, render pass into mip levels above 0, padded atlas sprites |
| `26.1` | Render state extraction, `CardinalLighting`, new pipeline builder states |
| `26.2` | `Gui.screen()`, `Hud`, `GpuFormat`, `GpuQueryPool`, reversed depth buffer |
| `26.3` | `com.mojang.renderpearl.api`, `executeSolid`, SDL window and input |
| `26.4` | `RenderPassLayout` and `PipelineBuilder`, `TextureResources`/`TextureHandle` and `AtlasManager`, improved fog sky pass and `SkyRenderer.renderSkyOccluder` |
