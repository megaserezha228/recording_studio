package com.studio.api.domain;

public final class StudioTypes {
    private StudioTypes() {
    }

    public enum Status {
        CREATED, CONFIRMED, IN_PROGRESS, COMPLETED, CANCELLED;

        public boolean allows(Status next) {
            return this == next || switch (this) {
                case CREATED -> next == CONFIRMED || next == CANCELLED;
                case CONFIRMED -> next == IN_PROGRESS || next == CANCELLED;
                case IN_PROGRESS -> next == COMPLETED || next == CANCELLED;
                default -> false;
            };
        }
    }

    public enum Priority {
        LOW, MEDIUM, HIGH
    }
    public enum Load {
        SHORT, STANDARD, LONG
    }
    public enum Role {
        VIEWER, EDITOR, ADMIN
    }
    public enum ClientRole {
        SOLO_ARTIST, BAND, PRODUCER, LABEL
    }
    public enum Operation {
        ARCHIVE, RESTORE, STATUS, ADD_TAG, REMOVE_TAG
    }
    public enum Mode {
        NEW, UPSERT
    }

    public enum Type {
        SINGLE(3000), ALBUM(2500), JINGLE(4000), VOICEOVER(2000), MIXING(3500);
        private final int rate;

        Type(int rate) {
            this.rate = rate;
        }

        public int price(int hours, Priority priority) {
            int base = hours * rate;
            return priority == Priority.HIGH ? base * 12 / 10 : base;
        }
    }
}
