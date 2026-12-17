package io.github.nikeschuh.rogueknight.audio;

/** Feedback for an accepted menu command, a cancel, or one rejected player action. */
public enum InterfaceCue {
    SELECT("select"), CANCEL("cancel"), FAILED("failed");

    private final String file;
    InterfaceCue(String name) { file = "audio/interface/" + name + ".wav"; }
    public String file() { return file; }
}
