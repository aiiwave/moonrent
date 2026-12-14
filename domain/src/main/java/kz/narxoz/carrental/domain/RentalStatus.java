package kz.narxoz.carrental.domain;

import java.util.List;

public sealed interface RentalStatus
        permits RentalStatus.Requested, RentalStatus.Approved, RentalStatus.Rented,
        RentalStatus.Rejected, RentalStatus.Cancelled {

    RentalStatus REQUESTED = new Requested();
    RentalStatus APPROVED = new Approved();
    RentalStatus RENTED = new Rented();
    RentalStatus REJECTED = new Rejected();
    RentalStatus CANCELLED = new Cancelled();

    String name();

    boolean isFinal();

    static List<RentalStatus> all() {
        return List.of(REQUESTED, APPROVED, RENTED, REJECTED, CANCELLED);
    }

    static RentalStatus parse(String text) {
        if (text != null) {
            for (RentalStatus status : all()) {
                if (status.name().equals(text.trim().toUpperCase())) {
                    return status;
                }
            }
        }
        throw new IllegalArgumentException("Unknown rental status: " + text);
    }

    record Requested() implements RentalStatus {
        public String name() {
            return "REQUESTED";
        }

        public boolean isFinal() {
            return false;
        }

        @Override
        public String toString() {
            return name();
        }
    }

    record Approved() implements RentalStatus {
        public String name() {
            return "APPROVED";
        }

        public boolean isFinal() {
            return false;
        }

        @Override
        public String toString() {
            return name();
        }
    }

    record Rented() implements RentalStatus {
        public String name() {
            return "RENTED";
        }

        public boolean isFinal() {
            return true;
        }

        @Override
        public String toString() {
            return name();
        }
    }

    record Rejected() implements RentalStatus {
        public String name() {
            return "REJECTED";
        }

        public boolean isFinal() {
            return true;
        }

        @Override
        public String toString() {
            return name();
        }
    }

    record Cancelled() implements RentalStatus {
        public String name() {
            return "CANCELLED";
        }

        public boolean isFinal() {
            return true;
        }

        @Override
        public String toString() {
            return name();
        }
    }
}
