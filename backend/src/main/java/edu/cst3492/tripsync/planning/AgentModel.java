package edu.cst3492.tripsync.planning;

/** Model adapter for the planning agent. Tests inject a fixed implementation. */
public interface AgentModel {

    boolean available();

    /** Sends one system and one user message and returns the raw assistant text. */
    String complete(String system, String user);
}
