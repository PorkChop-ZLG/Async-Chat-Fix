package com.zonlong.asyncchatfix.client;

/** Implemented on the client's persistent ChatListener. */
public interface ChatSessionState {
    void acf$invalidate();
    void acf$replaceOverlay();
}
