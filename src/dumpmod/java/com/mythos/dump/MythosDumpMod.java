package com.mythos.dump;

import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;

import org.lwjgl.input.Keyboard;

/**
 * 调试小模组：把脚边掉落物实体的全部可见信息导出来（剪贴板 + mythos-dump.txt）。
 * 用法：进游戏后按 K，或者在聊天框输入 /mdump [半径]。
 */
@Mod(modid = MythosDumpMod.MODID, name = "MythosDump", version = "1.0",
        clientSideOnly = true, acceptableRemoteVersions = "*")
public class MythosDumpMod {

    public static final String MODID = "mythosdump";

    private static KeyBinding dumpKey;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        ClientCommandHandler.instance.registerCommand(new DumpCommand());
        dumpKey = new KeyBinding("key.mythosdump.dump", Keyboard.KEY_K, "MythosDump");
        ClientRegistry.registerKeyBinding(dumpKey);
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onKeyInput(InputEvent.KeyInputEvent event) {
        if (dumpKey != null && dumpKey.isPressed()) {
            Dumper.run(8.0D);
        }
    }
}
