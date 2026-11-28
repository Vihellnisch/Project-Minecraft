package com.slop.projectminecraft.abno;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * What Der Freischütz says when you talk to him through the console: a marksman who sells his bullets and keeps the seventh
 * for himself. The lines (written for this mod) change with his Qliphoth counter, the Requests you've made and his egg.
 */
public final class FreischutzTalk {
    private FreischutzTalk() {}

    static final String[] CALM = {
            "A request? I can hit anything you can name. Anything at all.",
            "Six bullets go where you point. The seventh goes where I please. That is the price.",
            "Your window is thick. My bullets do not care.",
            "You stand there like a target. A habit worth breaking, in this place.",
            "Name the one you want gone, and pay. That is all a deal ever was.",
    };
    static final String[] TENSE = {
            "You keep me waiting in this box. Be careful how long.",
            "My finger itches. Choose your next words well.",
            "Somewhere in these halls, someone is standing in a straight line.",
    };
    static final String[] SEVENTH = {
            "Six for you. The next is mine. Do you have someone you love?",
            "Count your shots, friend. I always count mine.",
    };

    static void say(ServerPlayer p, WorkConsoleBlockEntity be, Enkephalin e) {
        String line;
        if (be.state() == WorkConsoleBlockEntity.EGG) line = "...";
        else {
            int req = e.requests(p.getUUID());
            String[] pool = be.qliphoth() <= 1 ? TENSE : req % 7 == 6 ? SEVENTH : CALM;
            line = pool[p.getRandom().nextInt(pool.length)];
        }
        p.sendSystemMessage(Component.literal("Der Freischütz: ").withStyle(ChatFormatting.BLUE)
                .append(Component.literal("\"" + line + "\"").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)));
    }
}
