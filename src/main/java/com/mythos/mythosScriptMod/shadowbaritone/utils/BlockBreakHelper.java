/*
 * This file is part of Baritone.
 *
 * Baritone is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Baritone is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with Baritone.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.mythos.mythosScriptMod.shadowbaritone.utils;

import com.mythos.mythosScriptMod.shadowbaritone.api.utils.IPlayerContext;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.RayTraceResult;

/**
 * @author Brady
 * @since 8/25/2018
 */
public final class BlockBreakHelper {

    private final IPlayerContext ctx;
    private boolean didBreakLastTick;
    private int miningDebugTicks;

    private void miningDebug(String message) {
        com.mythos.mythosScriptMod.config.ModConfig.debugLog(
                com.mythos.mythosScriptMod.config.DebugModule.MINING,
                "[break] thread=" + Thread.currentThread().getName() + " " + message);
    }

    BlockBreakHelper(IPlayerContext ctx) {
        this.ctx = ctx;
    }

    public void stopBreakingBlock() {
        // The player controller will never be null, but the player can be
        if (ctx.player() != null && didBreakLastTick) {
            if (!ctx.playerController().hasBrokenBlock()) {
                // insane bypass to check breaking succeeded
                ctx.playerController().setHittingBlock(true);
            }
            ctx.playerController().resetBlockRemoving();
            didBreakLastTick = false;
        }
    }

    public void tick(boolean isLeftClick) {
        RayTraceResult trace = ctx.objectMouseOver();
        boolean isBlockTrace = trace != null && trace.typeOfHit == RayTraceResult.Type.BLOCK;
        if (isLeftClick && com.mythos.mythosScriptMod.config.ModConfig.isDebugFlagEnabled(com.mythos.mythosScriptMod.config.DebugModule.MINING)
                && (!didBreakLastTick || miningDebugTicks++ % 100 == 0)) {
            miningDebug("input player=" + (ctx.player() == null ? "null" : ctx.player().getName())
                    + " left=" + isLeftClick + " trace=" + (trace == null ? "null" : trace.typeOfHit)
                    + " pos=" + (isBlockTrace ? trace.getBlockPos() : "none")
                    + " side=" + (isBlockTrace ? trace.sideHit : "none") + " continuing=" + didBreakLastTick);
        }

        if (isLeftClick && isBlockTrace) {
            if (!didBreakLastTick) {
                try {
                    ctx.playerController().syncHeldItem();
                    boolean clicked = ctx.playerController().clickBlock(trace.getBlockPos(), trace.sideHit);
                    miningDebug("start pos=" + trace.getBlockPos() + " side=" + trace.sideHit + " clickAccepted=" + clicked);
                } catch (RuntimeException | LinkageError e) {
                    miningDebug("start failed pos=" + trace.getBlockPos() + " exception=" + e);
                    throw e;
                }
                ctx.player().swingArm(EnumHand.MAIN_HAND);
            }

            // Attempt to break the block
            try {
                boolean damaged = ctx.playerController().onPlayerDamageBlock(trace.getBlockPos(), trace.sideHit);
                if (miningDebugTicks % 100 == 1) {
                    miningDebug("damage pos=" + trace.getBlockPos() + " accepted=" + damaged
                            + " state=" + ctx.world().getBlockState(trace.getBlockPos()));
                }
                if (damaged) ctx.player().swingArm(EnumHand.MAIN_HAND);
            } catch (RuntimeException | LinkageError e) {
                miningDebug("damage failed pos=" + trace.getBlockPos() + " exception=" + e);
                throw e;
            }

            ctx.playerController().setHittingBlock(false);

            didBreakLastTick = true;
        } else if (didBreakLastTick) {
            stopBreakingBlock();
            didBreakLastTick = false;
        }
    }
}
