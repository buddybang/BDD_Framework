package com.automation.framework.core;

/** Where a step runs. A scenario starts on WEB, or on MOBILE when it is tagged @mobile. */
public enum Platform {
    WEB("web"),
    MOBILE("mobile");

    private final String folder;

    Platform(String folder) {
        this.folder = folder;
    }

    /** The folder under src/test/resources/locators that holds this platform's pages. */
    public String folder() {
        return folder;
    }
}
