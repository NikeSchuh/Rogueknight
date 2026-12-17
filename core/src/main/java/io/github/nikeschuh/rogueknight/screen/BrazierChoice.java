package io.github.nikeschuh.rogueknight.screen;

import io.github.nikeschuh.rogueknight.content.ContentId;

/** A small, permanent choice at Ashwick's opening brazier. */
enum BrazierChoice {
    TEND("Keep the flame lit", "rogueknight:choice/ashwick-brazier/tend"),
    BANK("Bank the embers", "rogueknight:choice/ashwick-brazier/bank");

    static final ContentId INSPECTED = new ContentId("rogueknight:fact/ashwick-brazier");
    static final ContentId DECISION = new ContentId("rogueknight:choice/ashwick-brazier");
    final String label;
    final ContentId flag;

    BrazierChoice(String label, String flag) {
        this.label = label;
        this.flag = new ContentId(flag);
    }
}
