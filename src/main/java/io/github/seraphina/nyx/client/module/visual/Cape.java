package io.github.seraphina.nyx.client.module.visual;

import io.github.seraphina.nyx.client.module.Category;
import io.github.seraphina.nyx.client.module.Module;
import io.github.seraphina.nyx.client.module.ModuleInfo;
import io.github.seraphina.nyx.client.value.ValueBuild;
import io.github.seraphina.nyx.client.value.impl.EnumValue;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

@ModuleInfo(name = "nyxclient.module.cape.name", description = "nyxclient.module.cape.description", category = Category.VISUAL)
public class Cape extends Module {
    public static final Cape INSTANCE = new Cape();

    public final EnumValue<Mode> mode = ValueBuild.enumSetting("mode", Mode.SELF, this);
    public final EnumValue<CapeType> capeType = ValueBuild.enumSetting("cape type", CapeType.NYX, this);

    

    

    

    

    

    

    public boolean shouldForceCape(AbstractClientPlayer player) {
        return isEnabled() && (mode.is(Mode.ALL_PLAYERS) || isLocalPlayer(player.getUUID()));
    }

    public ResourceLocation texture() { return capeType.getValue().texture(); }

    private boolean isLocalPlayer(UUID uuid) {
        return mc.getUser() != null && uuid != null && uuid.equals(mc.getUser().getGameProfile().getId());
    }

    public enum Mode {
        SELF("Self"),
        ALL_PLAYERS("All Players");

        private final String displayName;

        Mode(String displayName) {
            this.displayName = displayName;
        }

        @Override
        public String toString() {
            return displayName;
        }
    }

    public enum CapeType {
        NYX("Nyx", "cape.png"),
        LIQUID_BOUNCE("LiquidBounce", "liquidbounce.png"),
        MIO("Mio", "mio.png"),
        CRUCIFIX("CrucifiX", "opal.png"),
        RISE("Rise", "rise.png"),
        VAPE_LITE("VapeLite", "vapelite.png"),
        VAPE_V4("VapeV4", "vapev4.png"),
        NUM_15("15", "15.png"),
        AIXIN("aixin", "aixin.png"),
        LIU_3("Liu3", "liu3.png"),
        LIU_HUA("LiuHua", "liuhua.png"),
        LIU_HUA_2("LiuHua2", "liuhua2.png"),
        SAN_JIU("SanJiu", "sanjiu.png");

        private final String displayName;
        private final ResourceLocation texture;

        CapeType(String displayName, String fileName) {
            this.displayName = displayName;
            this.texture = new ResourceLocation("nyxclient", "cape/" + fileName);
        }

        private ResourceLocation texture() {
            return texture;
        }

        @Override
        public String toString() {
            return displayName;
        }
    }
}
