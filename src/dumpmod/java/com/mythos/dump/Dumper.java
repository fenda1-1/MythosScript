package com.mythos.dump;

import java.io.File;
import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.event.ClickEvent;
import net.minecraft.util.text.event.HoverEvent;

/**
 * 把半径内的掉落物 / 经验球逐条导出成文本，方便照着写拾取过滤表达式。
 */
public final class Dumper {

    private Dumper() {
    }

    public static void run(double radius) {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayer player = mc.player;
        if (player == null || player.world == null) {
            notify(mc, TextFormatting.RED + "[MythosDump] 没进世界，先上线再按");
            return;
        }

        List<Entity> found = new ArrayList<>();
        for (Entity e : player.world.loadedEntityList) {
            if (!(e instanceof EntityItem) && !(e instanceof EntityXPOrb)) {
                continue;
            }
            if (player.getDistanceSq(e) > radius * radius) {
                continue;
            }
            found.add(e);
        }
        Collections.sort(found, new Comparator<Entity>() {
            @Override
            public int compare(Entity a, Entity b) {
                return Double.compare(player.getDistanceSq(a), player.getDistanceSq(b));
            }
        });

        StringBuilder sb = new StringBuilder();
        sb.append("MythosDump radius=").append(radius)
                .append(" count=").append(found.size())
                .append(" player=").append(player.getName())
                .append(" time=").append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()))
                .append('\n');
        sb.append("==============================\n");

        int index = 0;
        for (Entity e : found) {
            index++;
            sb.append('\n').append("#").append(index).append(" 距离=")
                    .append(String.format(java.util.Locale.ROOT, "%.2f", Math.sqrt(player.getDistanceSq(e))))
                    .append('\n');
            sb.append("  entityClass=").append(e.getClass().getName()).append('\n');
            sb.append("  entityName=").append(safe(e.getName())).append('\n');
            sb.append("  displayName=").append(text(e.getDisplayName())).append('\n');
            sb.append("  customName=").append(e.hasCustomName() ? safe(e.getCustomNameTag()) : "(无)").append('\n');
            sb.append("  entityId=").append(e.getEntityId()).append('\n');

            NBTTagCompound entityTag = new NBTTagCompound();
            try {
                e.writeToNBT(entityTag);
                sb.append("  --- 实体NBT ---\n").append(indent(entityTag.toString())).append('\n');
            } catch (Throwable t) {
                sb.append("  --- 实体NBT读取失败: ").append(t).append('\n');
            }

            if (e instanceof EntityItem) {
                ItemStack stack = ((EntityItem) e).getItem();
                appendStack(sb, mc, player, stack);
            }
            sb.append("------------------------------\n");
        }

        String content = sb.toString();
        writeFile(content);
        GuiScreen.setClipboardString(content);
        notify(mc, TextFormatting.AQUA + "[MythosDump] 导出 " + found.size()
                + " 条，已复制到剪贴板，也存到 mythos-dump.txt");
    }

    private static void appendStack(StringBuilder sb, Minecraft mc, EntityPlayer player, ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            sb.append("  itemStack=(空)\n");
            return;
        }
        sb.append("  itemName=").append(safe(stack.getDisplayName())).append('\n');
        sb.append("  registryName=").append(String.valueOf(stack.getItem().getRegistryName())).append('\n');
        sb.append("  count=").append(stack.getCount()).append(" meta=").append(stack.getMetadata()).append('\n');
        sb.append("  hasDisplay=").append(stack.hasDisplayName()).append('\n');

        NBTTagCompound tag = stack.getTagCompound();
        sb.append("  --- 物品NBT ---\n").append(tag == null ? "(无)\n" : indent(tag.toString()) + "\n");

        try {
            List<String> tooltip = stack.getTooltip(player, mc.gameSettings.advancedItemTooltips
                    ? net.minecraft.client.util.ITooltipFlag.TooltipFlags.ADVANCED
                    : net.minecraft.client.util.ITooltipFlag.TooltipFlags.NORMAL);
            sb.append("  --- tooltip ---\n");
            for (String line : tooltip) {
                sb.append("    ").append(strip(line)).append('\n');
            }
        } catch (Throwable t) {
            sb.append("  --- tooltip读取失败: ").append(t).append('\n');
        }

        try {
            sb.append("  --- lore ---\n");
            if (tag != null && tag.hasKey("display", 10)) {
                NBTTagCompound display = tag.getCompoundTag("display");
                if (display.hasKey("Lore", 9)) {
                    net.minecraft.nbt.NBTTagList lore = display.getTagList("Lore", 8);
                    for (int i = 0; i < lore.tagCount(); i++) {
                        sb.append("    ").append(lore.getStringTagAt(i)).append('\n');
                    }
                }
            }
        } catch (Throwable t) {
            sb.append("  --- lore读取失败: ").append(t).append('\n');
        }
    }

    private static String indent(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "    (空)";
        }
        return "    " + raw.replace("\n", "\n    ");
    }

    private static String strip(String line) {
        return line == null ? "" : TextFormatting.getTextWithoutFormattingCodes(line);
    }

    private static String text(ITextComponent component) {
        if (component == null) {
            return "(空)";
        }
        return strip(component.getUnformattedText());
    }

    private static String safe(String value) {
        return value == null ? "(空)" : strip(value);
    }

    private static void writeFile(String content) {
        try {
            File baseDir = Minecraft.getMinecraft().mcDataDir;
            if (baseDir == null) {
                baseDir = new File(".");
            }
            File file = new File(baseDir, "mythos-dump.txt");
            PrintWriter writer = new PrintWriter(file, "UTF-8");
            try {
                writer.print(content);
            } finally {
                writer.close();
            }
        } catch (Throwable ignored) {
            // 写文件失败不影响剪贴板
        }
    }

    private static void notify(Minecraft mc, String message) {
        if (mc.player != null) {
            mc.player.sendMessage(new net.minecraft.util.text.TextComponentString(message));
        }
    }

}
