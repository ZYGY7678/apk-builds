package com.gemini.agent;

/** Thin facade: technical/status lines show up in the chat as small step lines. */
public class AgentLog {
    public static void add(String s) {
        ChatStore.step(s);
    }
}