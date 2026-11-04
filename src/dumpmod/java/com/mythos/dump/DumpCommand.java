package com.mythos.dump;

import java.util.Collections;
import java.util.List;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;

/** /mdump [半径]，只在本机客户端执行，不走服务器。 */
public class DumpCommand extends CommandBase {

    @Override
    public String getName() {
        return "mdump";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/mdump [半径]";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 0;
    }

    @Override
    public List<String> getAliases() {
        return Collections.singletonList("mythosdump");
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        double radius = 8.0D;
        if (args.length > 0) {
            try {
                radius = Double.parseDouble(args[0]);
            } catch (NumberFormatException ignored) {
                radius = 8.0D;
            }
        }
        if (radius <= 0.0D || radius > 64.0D) {
            radius = 8.0D;
        }
        Dumper.run(radius);
    }
}
