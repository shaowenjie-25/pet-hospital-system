package com.pawcare.domain;

import java.util.List;

public final class DomainConstants {
    private DomainConstants() {
    }

    public static final class Role {
        public static final String OWNER = "OWNER";
        public static final String VET = "VET";
        public static final String ADMIN = "ADMIN";

        public static final List<String> ALL = List.of(OWNER, VET, ADMIN);
        private Role() {
        }
    }

    public static final class ApptStatus {
        public static final String BOOKED = "BOOKED";
        public static final String CHECKED_IN = "CHECKED_IN";
        public static final String IN_CONSULT = "IN_CONSULT";
        public static final String FINISHED = "FINISHED";
        public static final String CANCELLED = "CANCELLED";
        public static final String NO_SHOW = "NO_SHOW";

        /** 占用号源、未结束的预约状态。 */
        public static final List<String> ACTIVE = List.of(BOOKED, CHECKED_IN, IN_CONSULT);
        private ApptStatus() {
        }
    }

    public static final class BillStatus {
        public static final String UNPAID = "UNPAID";
        public static final String PAID = "PAID";
        public static final String REFUNDED = "REFUNDED";
        private BillStatus() {
        }
    }

    public static final class Period {
        public static final String AM = "AM";
        public static final String PM = "PM";
        public static final List<String> ALL = List.of(AM, PM);

        public static String text(String period) {
            return AM.equals(period) ? "上午" : PM.equals(period) ? "下午" : period;
        }

        private Period() {
        }
    }
}
