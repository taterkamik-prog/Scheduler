
// Main.java
// ============================================================
// Unit Scheduler (Console App)
// ============================================================
// Purpose:
// - Manage Wing/Group/Squadron/Section structure
// - Manage Employees (including rater/ratee and section memberships)
// - Manage Section-specific Additional Duties (with required counts)
// - Create Shift Templates and generate repeating shift schedules:
//    * Weekly weekday ranges (e.g., Monday -> Friday)
//    * Rotation teams (e.g., Red/White/Blue 6-day rotation, 2 days each)
// - Create non-shift events (appointments, training, TDY, leave, etc.)
// - Views: Daily / Weekly / Monthly calendar + hourly employee view
// - Availability dashboard and duty assignment reports
//
// Notes about behavior:
// - Shift blocks are stored as events of type SHIFT.
// - Non-shift events do not conflict with SHIFT blocks.
// - Non-shift events ARE checked for overlap against other non-shift events.
// - Some overlaps are "hard conflicts" and cannot be saved (e.g., Leave vs TDY).
// - Events are also checked against shift hours to warn if outside duty time.
// - All menus allow backing out by entering: b
//
// Files:
// - wings.csv, groups.csv, squadrons.csv, sections.csv, employees.csv, shifts.csv, events.csv
//
// ============================================================

import java.io.*;
import java.time.*;
import java.time.format.*;
import java.time.temporal.*;
import java.util.*;

public class Main {
    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);

        Store store = new Store();
        store.loadAll();

        while (true) {
            System.out.println("\n=== MAIN MENU ===");
            System.out.println("1) Organization");
            System.out.println("2) Employees");
            System.out.println("3) Additional Duties");
            System.out.println("4) Shift Templates & Shift Scheduling");
            System.out.println("5) Events (Appointments/TDY/Leave/etc)");
            System.out.println("6) Views & Reports");
            System.out.println("7) Save");
            System.out.println("8) Save & Exit");

            Integer choice = Input.readIntOrBack(sc, "Choice: ");
            if (choice == null) continue;

            if (choice == 1) Menus.organizationMenu(sc, store);
            else if (choice == 2) Menus.employeesMenu(sc, store);
            else if (choice == 3) Menus.dutiesMenu(sc, store);
            else if (choice == 4) Menus.shiftsMenu(sc, store);
            else if (choice == 5) Menus.eventsMenu(sc, store);
            else if (choice == 6) Menus.viewsMenu(sc, store);
            else if (choice == 7) { store.saveAll(); System.out.println("Saved."); }
            else if (choice == 8) { store.saveAll(); System.out.println("Saved. Exiting."); break; }
            else System.out.println("Invalid choice.");
        }

        sc.close();
    }
}

// ============================================================
// INPUT HELPERS
// ============================================================
// Responsibilities:
// - Read console input safely
// - Provide a consistent "b = back" escape hatch
// - Accept flexible date/time formats
// ============================================================
class Input {

    static boolean isBack(String s) {
        return s != null && s.trim().equalsIgnoreCase("b");
    }

    static String readStringOrBack(Scanner sc, String prompt) {
        System.out.print(prompt);
        String s = sc.nextLine();
        if (isBack(s)) return null;
        return s.trim();
    }

    static String readNonEmptyStringOrBack(Scanner sc, String prompt) {
        while (true) {
            String s = readStringOrBack(sc, prompt);
            if (s == null) return null;
            if (!s.trim().isEmpty()) return s.trim();
            System.out.println("Enter a value (or b to back).");
        }
    }

    static Integer readIntOrBack(Scanner sc, String prompt) {
        while (true) {
            String s = readStringOrBack(sc, prompt);
            if (s == null) return null;
            if (s.isEmpty()) return null;
            try { return Integer.parseInt(s.trim()); }
            catch (Exception ex) { System.out.println("Enter a whole number (or b to back)."); }
        }
    }

    static LocalDate readDateOrBack(Scanner sc, String prompt) {
        while (true) {
            String s = readStringOrBack(sc, prompt);
            if (s == null) return null;
            if (s.isEmpty()) return null;
            LocalDate d = parseDateFlexible(s);
            if (d != null) return d;
            System.out.println("Enter a date like 2026-02-01 or 2/1/2026 (or b to back).");
        }
    }

    static LocalTime readTimeOrBack(Scanner sc, String prompt) {
        while (true) {
            String s = readStringOrBack(sc, prompt);
            if (s == null) return null;
            if (s.isEmpty()) return null;
            LocalTime t = parseTimeFlexible(s);
            if (t != null) return t;
            System.out.println("Enter a time like 07:00, 7:00, 0700, or 7 (or b to back).");
        }
    }

    static LocalDateTime readDateTimeOrBack(Scanner sc, String prompt) {
        while (true) {
            String s = readStringOrBack(sc, prompt);
            if (s == null) return null;
            if (s.isEmpty()) return null;

            // Supported examples:
            // 2026-02-01 07:00
            // 2/1/2026 0700
            // 2026-02-01T07:00
            LocalDateTime dt = parseDateTimeFlexible(s);
            if (dt != null) return dt;

            System.out.println("Enter date+time like 2026-02-01 07:00 (or b to back).");
        }
    }

    static DayOfWeek readDayOfWeekOrBack(Scanner sc, String prompt) {
        while (true) {
            String s = readStringOrBack(sc, prompt);
            if (s == null) return null;
            if (s.isEmpty()) return null;

            DayOfWeek dow = parseDayOfWeek(s);
            if (dow != null) return dow;

            System.out.println("Enter a weekday like Monday, Mon, Tue (or b to back).");
        }
    }

    static boolean confirmYesNo(Scanner sc, String prompt) {
        while (true) {
            System.out.print(prompt);
            String s = sc.nextLine().trim();
            if (s.equalsIgnoreCase("y") || s.equalsIgnoreCase("yes")) return true;
            if (s.equalsIgnoreCase("n") || s.equalsIgnoreCase("no")) return false;
            System.out.println("Enter y/n.");
        }
    }

    // --------------------------
    // Flexible parsing helpers
    // --------------------------

    static LocalDate parseDateFlexible(String s) {
        String t = s.trim();
        List<DateTimeFormatter> fmts = Arrays.asList(
                DateTimeFormatter.ISO_LOCAL_DATE,
                DateTimeFormatter.ofPattern("M/d/uuuu"),
                DateTimeFormatter.ofPattern("M/d/uu"),
                DateTimeFormatter.ofPattern("MM/dd/uuuu"),
                DateTimeFormatter.ofPattern("MM/dd/uu")
        );
        for (DateTimeFormatter f : fmts) {
            try { return LocalDate.parse(t, f); }
            catch (Exception ignored) {}
        }
        return null;
    }

    static LocalTime parseTimeFlexible(String s) {
        String t = s.trim();

        // HH:mm
        List<DateTimeFormatter> fmts = Arrays.asList(
                DateTimeFormatter.ofPattern("H:mm"),
                DateTimeFormatter.ofPattern("HH:mm")
        );
        for (DateTimeFormatter f : fmts) {
            try { return LocalTime.parse(t, f); }
            catch (Exception ignored) {}
        }

        // HHmm or H
        String digits = t.replace(":", "").trim();
        if (digits.matches("\\d{1,4}")) {
            try {
                if (digits.length() <= 2) {
                    int h = Integer.parseInt(digits);
                    return LocalTime.of(h, 0);
                }
                if (digits.length() == 3) {
                    int h = Integer.parseInt(digits.substring(0, 1));
                    int m = Integer.parseInt(digits.substring(1));
                    return LocalTime.of(h, m);
                }
                if (digits.length() == 4) {
                    int h = Integer.parseInt(digits.substring(0, 2));
                    int m = Integer.parseInt(digits.substring(2));
                    return LocalTime.of(h, m);
                }
            } catch (Exception ignored) {}
        }

        return null;
    }

    static LocalDateTime parseDateTimeFlexible(String s) {
        String t = s.trim();

        // Try ISO with T
        try { return LocalDateTime.parse(t, DateTimeFormatter.ISO_LOCAL_DATE_TIME); }
        catch (Exception ignored) {}

        // Split on space
        String[] parts = t.split("\\s+");
        if (parts.length >= 2) {
            LocalDate d = parseDateFlexible(parts[0]);
            LocalTime time = parseTimeFlexible(parts[1]);
            if (d != null && time != null) return LocalDateTime.of(d, time);
        }

        return null;
    }

    static DayOfWeek parseDayOfWeek(String s) {
        String t = s.trim().toUpperCase(Locale.US);
        if (t.length() >= 3) t = t.substring(0, 3);

        if (t.equals("MON")) return DayOfWeek.MONDAY;
        if (t.equals("TUE")) return DayOfWeek.TUESDAY;
        if (t.equals("WED")) return DayOfWeek.WEDNESDAY;
        if (t.equals("THU")) return DayOfWeek.THURSDAY;
        if (t.equals("FRI")) return DayOfWeek.FRIDAY;
        if (t.equals("SAT")) return DayOfWeek.SATURDAY;
        if (t.equals("SUN")) return DayOfWeek.SUNDAY;

        return null;
    }
}

// ============================================================
// MENUS
// ============================================================
// Responsibilities:
// - Each menu stays in a loop until user chooses Back
// - Each menu calls Store methods for data operations
// ============================================================
class Menus {

    // ------------------------------------------------------------
    // Organization Menu
    // ------------------------------------------------------------
    static void organizationMenu(Scanner sc, Store st) {
        while (true) {
            System.out.println("\n--- ORGANIZATION ---");
            System.out.println("1) Create Wing");
            System.out.println("2) Create Group");
            System.out.println("3) Create Squadron");
            System.out.println("4) Create Section");
            System.out.println("5) Edit Wing");
            System.out.println("6) Edit Group");
            System.out.println("7) Edit Squadron");
            System.out.println("8) Edit Section");
            System.out.println("9) Delete Wing");
            System.out.println("10) Delete Group");
            System.out.println("11) Delete Squadron");
            System.out.println("12) Delete Section");
            System.out.println("13) Assign Group -> Wing");
            System.out.println("14) Assign Squadron -> Group");
            System.out.println("15) Assign Section -> Squadron");
            System.out.println("16) List All");
            System.out.println("17) Back");

            Integer c = Input.readIntOrBack(sc, "Choice: ");
            if (c == null) continue;

            if (c == 1) createWing(sc, st);
            else if (c == 2) createGroup(sc, st);
            else if (c == 3) createSquadron(sc, st);
            else if (c == 4) createSection(sc, st);
            else if (c == 5) editWing(sc, st);
            else if (c == 6) editGroup(sc, st);
            else if (c == 7) editSquadron(sc, st);
            else if (c == 8) editSection(sc, st);
            else if (c == 9) deleteWing(sc, st);
            else if (c == 10) deleteGroup(sc, st);
            else if (c == 11) deleteSquadron(sc, st);
            else if (c == 12) deleteSection(sc, st);
            else if (c == 13) assignGroupToWing(sc, st);
            else if (c == 14) assignSquadronToGroup(sc, st);
            else if (c == 15) assignSectionToSquadron(sc, st);
            else if (c == 16) listOrg(st);
            else if (c == 17) return;
            else System.out.println("Invalid choice.");
        }
    }

    // ------------------------------------------------------------
    // Employees Menu
    // ------------------------------------------------------------
    static void employeesMenu(Scanner sc, Store st) {
        while (true) {
            System.out.println("\n--- EMPLOYEES ---");
            System.out.println("1) Add Employee");
            System.out.println("2) Edit Employee");
            System.out.println("3) Delete Employee");
            System.out.println("4) List Employees");
            System.out.println("5) View Employee Details");
            System.out.println("6) Assign Employee to Section");
            System.out.println("7) Remove Employee from Section");
            System.out.println("8) Assign Additional Duty");
            System.out.println("9) Remove Additional Duty");
            System.out.println("10) Assign/Clear Rater");
            System.out.println("11) Duty Report for Employee");
            System.out.println("12) Back");

            Integer c = Input.readIntOrBack(sc, "Choice: ");
            if (c == null) continue;

            if (c == 1) addEmployee(sc, st);
            else if (c == 2) editEmployee(sc, st);
            else if (c == 3) deleteEmployee(sc, st);
            else if (c == 4) listEmployees(st);
            else if (c == 5) viewEmployeeDetails(sc, st);
            else if (c == 6) assignEmployeeToSection(sc, st);
            else if (c == 7) removeEmployeeFromSection(sc, st);
            else if (c == 8) assignDutyToEmployee(sc, st);
            else if (c == 9) removeDutyFromEmployee(sc, st);
            else if (c == 10) assignOrClearRater(sc, st);
            else if (c == 11) reportDutiesByEmployee(sc, st);
            else if (c == 12) return;
            else System.out.println("Invalid choice.");
        }
    }

    // ------------------------------------------------------------
    // Additional Duties Menu
    // ------------------------------------------------------------
    static void dutiesMenu(Scanner sc, Store st) {
        while (true) {
            System.out.println("\n--- ADDITIONAL DUTIES (BY SECTION) ---");
            System.out.println("1) View Duties for Section");
            System.out.println("2) Add Duty to Section");
            System.out.println("3) Edit Duty Count");
            System.out.println("4) Rename Duty");
            System.out.println("5) Delete Duty");
            System.out.println("6) Duty Report (Who has what)");
            System.out.println("7) Back");

            Integer c = Input.readIntOrBack(sc, "Choice: ");
            if (c == null) continue;

            if (c == 1) viewSectionDuties(sc, st);
            else if (c == 2) addDutyToSection(sc, st);
            else if (c == 3) editDutyCount(sc, st);
            else if (c == 4) renameDuty(sc, st);
            else if (c == 5) deleteDuty(sc, st);
            else if (c == 6) reportDutiesBySection(sc, st);
            else if (c == 7) return;
            else System.out.println("Invalid choice.");
        }
    }

    // ------------------------------------------------------------
    // Shifts Menu
    // ------------------------------------------------------------
    static void shiftsMenu(Scanner sc, Store st) {
        while (true) {
            System.out.println("\n--- SHIFT TEMPLATES & SHIFT SCHEDULING ---");
            System.out.println("1) Create Shift Template");
            System.out.println("2) Edit Shift Template");
            System.out.println("3) Delete Shift Template");
            System.out.println("4) List Shift Templates");
            System.out.println("5) Generate Shift Schedule (repeat pattern)");
            System.out.println("6) Delete Shift Blocks in Date Range");
            System.out.println("7) Back");

            Integer c = Input.readIntOrBack(sc, "Choice: ");
            if (c == null) continue;

            if (c == 1) createShiftTemplate(sc, st);
            else if (c == 2) editShiftTemplate(sc, st);
            else if (c == 3) deleteShiftTemplate(sc, st);
            else if (c == 4) listShiftTemplates(st);
            else if (c == 5) generateShiftSchedule(sc, st);
            else if (c == 6) deleteShiftBlocks(sc, st);
            else if (c == 7) return;
            else System.out.println("Invalid choice.");
        }
    }

    // ------------------------------------------------------------
    // Events Menu
    // ------------------------------------------------------------
    static void eventsMenu(Scanner sc, Store st) {
        while (true) {
            System.out.println("\n--- EVENTS ---");
            System.out.println("1) Create Employee Event");
            System.out.println("2) Edit Employee Event");
            System.out.println("3) Delete Employee Event");
            System.out.println("4) List Employee Events (by date range)");
            System.out.println("5) Create Drill Day");
            System.out.println("6) Create Alternate Drill Day");
            System.out.println("7) Back");

            Integer c = Input.readIntOrBack(sc, "Choice: ");
            if (c == null) continue;

            if (c == 1) createEmployeeEvent(sc, st);
            else if (c == 2) editEmployeeEvent(sc, st);
            else if (c == 3) deleteEmployeeEvent(sc, st);
            else if (c == 4) listEmployeeEvents(sc, st);
            else if (c == 5) createGlobalDayEvent(sc, st, EventType.DRILL_DAY);
            else if (c == 6) createGlobalDayEvent(sc, st, EventType.ALT_DRILL_DAY);
            else if (c == 7) return;
            else System.out.println("Invalid choice.");
        }
    }

    // ------------------------------------------------------------
    // Views Menu
    // ------------------------------------------------------------
    static void viewsMenu(Scanner sc, Store st) {
        while (true) {
            System.out.println("\n--- VIEWS & REPORTS ---");
            System.out.println("1) Daily Schedule & Availability View");
            System.out.println("2) Weekly Schedule & Availability View");
            System.out.println("3) Monthly Calendar Summary");
            System.out.println("4) Hourly Employee View (one day)");
            System.out.println("5) Availability Dashboard (date range)");
            System.out.println("6) Back");

            Integer c = Input.readIntOrBack(sc, "Choice: ");
            if (c == null) continue;

            if (c == 1) viewDaily(sc, st);
            else if (c == 2) viewWeekly(sc, st);
            else if (c == 3) viewMonthly(sc, st);
            else if (c == 4) viewHourlyEmployee(sc, st);
            else if (c == 5) viewAvailabilityDashboard(sc, st);
            else if (c == 6) return;
            else System.out.println("Invalid choice.");
        }
    }

    // ============================================================
    // ORGANIZATION ACTIONS
    // ============================================================

    static void createWing(Scanner sc, Store st) {
        String id = st.normId(Input.readNonEmptyStringOrBack(sc, "Wing ID: "));
        if (id == null) return;
        if (st.findWing(id) != null) { System.out.println("Wing ID exists."); return; }

        String name = st.normText(Input.readNonEmptyStringOrBack(sc, "Wing Name: "));
        if (name == null) return;

        st.wings.add(new Wing(id, name));
        System.out.println("Created.");
    }

    static void createGroup(Scanner sc, Store st) {
        String id = st.normId(Input.readNonEmptyStringOrBack(sc, "Group ID: "));
        if (id == null) return;
        if (st.findGroup(id) != null) { System.out.println("Group ID exists."); return; }

        String name = st.normText(Input.readNonEmptyStringOrBack(sc, "Group Name: "));
        if (name == null) return;

        st.groups.add(new Group(id, name));
        System.out.println("Created.");
    }

    static void createSquadron(Scanner sc, Store st) {
        String id = st.normId(Input.readNonEmptyStringOrBack(sc, "Squadron ID: "));
        if (id == null) return;
        if (st.findSquadron(id) != null) { System.out.println("Squadron ID exists."); return; }

        String name = st.normText(Input.readNonEmptyStringOrBack(sc, "Squadron Name: "));
        if (name == null) return;

        st.squadrons.add(new Squadron(id, name));
        System.out.println("Created.");
    }

    static void createSection(Scanner sc, Store st) {
        String id = st.normId(Input.readNonEmptyStringOrBack(sc, "Section ID: "));
        if (id == null) return;
        if (st.findSection(id) != null) { System.out.println("Section ID exists."); return; }

        String name = st.normText(Input.readNonEmptyStringOrBack(sc, "Section Name: "));
        if (name == null) return;

        st.sections.add(new Section(id, name));
        System.out.println("Created.");
    }

    static void editWing(Scanner sc, Store st) {
        listWings(st);
        String id = st.normId(Input.readNonEmptyStringOrBack(sc, "Wing ID: "));
        if (id == null) return;
        Wing w = st.findWing(id);
        if (w == null) { System.out.println("Wing not found."); return; }

        String name = st.normText(Input.readNonEmptyStringOrBack(sc, "New Name: "));
        if (name == null) return;
        w.name = name;
        System.out.println("Updated.");
    }

    static void editGroup(Scanner sc, Store st) {
        listGroups(st);
        String id = st.normId(Input.readNonEmptyStringOrBack(sc, "Group ID: "));
        if (id == null) return;
        Group g = st.findGroup(id);
        if (g == null) { System.out.println("Group not found."); return; }

        String name = st.normText(Input.readNonEmptyStringOrBack(sc, "New Name: "));
        if (name == null) return;
        g.name = name;
        System.out.println("Updated.");
    }

    static void editSquadron(Scanner sc, Store st) {
        listSquadrons(st);
        String id = st.normId(Input.readNonEmptyStringOrBack(sc, "Squadron ID: "));
        if (id == null) return;
        Squadron sq = st.findSquadron(id);
        if (sq == null) { System.out.println("Squadron not found."); return; }

        String name = st.normText(Input.readNonEmptyStringOrBack(sc, "New Name: "));
        if (name == null) return;
        sq.name = name;
        System.out.println("Updated.");
    }

    static void editSection(Scanner sc, Store st) {
        listSections(st);
        String id = st.normId(Input.readNonEmptyStringOrBack(sc, "Section ID: "));
        if (id == null) return;
        Section sec = st.findSection(id);
        if (sec == null) { System.out.println("Section not found."); return; }

        String name = st.normText(Input.readNonEmptyStringOrBack(sc, "New Name: "));
        if (name == null) return;
        sec.name = name;
        System.out.println("Updated.");
    }

    static void deleteWing(Scanner sc, Store st) {
        listWings(st);
        String id = st.normId(Input.readNonEmptyStringOrBack(sc, "Wing ID: "));
        if (id == null) return;
        Wing w = st.findWing(id);
        if (w == null) { System.out.println("Wing not found."); return; }

        for (Group g : st.groups) if (g.wingId.equalsIgnoreCase(id)) g.wingId = "";
        st.wings.remove(w);
        System.out.println("Deleted. Groups unassigned.");
    }

    static void deleteGroup(Scanner sc, Store st) {
        listGroups(st);
        String id = st.normId(Input.readNonEmptyStringOrBack(sc, "Group ID: "));
        if (id == null) return;
        Group g = st.findGroup(id);
        if (g == null) { System.out.println("Group not found."); return; }

        for (Squadron sq : st.squadrons) if (sq.groupId.equalsIgnoreCase(id)) sq.groupId = "";
        st.groups.remove(g);
        System.out.println("Deleted. Squadrons unassigned.");
    }

    static void deleteSquadron(Scanner sc, Store st) {
        listSquadrons(st);
        String id = st.normId(Input.readNonEmptyStringOrBack(sc, "Squadron ID: "));
        if (id == null) return;
        Squadron sq = st.findSquadron(id);
        if (sq == null) { System.out.println("Squadron not found."); return; }

        for (Section sec : st.sections) if (sec.squadronId.equalsIgnoreCase(id)) sec.squadronId = "";
        st.squadrons.remove(sq);
        System.out.println("Deleted. Sections unassigned.");
    }

    static void deleteSection(Scanner sc, Store st) {
        listSections(st);
        String id = st.normId(Input.readNonEmptyStringOrBack(sc, "Section ID: "));
        if (id == null) return;
        Section sec = st.findSection(id);
        if (sec == null) { System.out.println("Section not found."); return; }

        // Remove membership + duty assignments from employees
        for (Employee e : st.employees) {
            e.sectionIds.removeIf(x -> x.equalsIgnoreCase(id));
            e.dutyAssignments.removeIf(a -> a.sectionId.equalsIgnoreCase(id));
        }

        // Remove duties scoped to this section (employee assignments were removed above)
        st.sections.remove(sec);
        System.out.println("Deleted. Memberships and duties cleared.");
    }

    static void assignGroupToWing(Scanner sc, Store st) {
        listGroups(st);
        String gid = st.normId(Input.readNonEmptyStringOrBack(sc, "Group ID: "));
        if (gid == null) return;
        Group g = st.findGroup(gid);
        if (g == null) { System.out.println("Group not found."); return; }

        listWings(st);
        String wid = st.normId(Input.readStringOrBack(sc, "Wing ID (blank to unassign): "));
        if (wid == null) return;

        if (wid.isEmpty()) { g.wingId = ""; System.out.println("Unassigned."); return; }
        Wing w = st.findWing(wid);
        if (w == null) { System.out.println("Wing not found."); return; }

        g.wingId = w.wingId;
        System.out.println("Assigned.");
    }

    static void assignSquadronToGroup(Scanner sc, Store st) {
        listSquadrons(st);
        String sid = st.normId(Input.readNonEmptyStringOrBack(sc, "Squadron ID: "));
        if (sid == null) return;
        Squadron sq = st.findSquadron(sid);
        if (sq == null) { System.out.println("Squadron not found."); return; }

        listGroups(st);
        String gid = st.normId(Input.readStringOrBack(sc, "Group ID (blank to unassign): "));
        if (gid == null) return;

        if (gid.isEmpty()) { sq.groupId = ""; System.out.println("Unassigned."); return; }
        Group g = st.findGroup(gid);
        if (g == null) { System.out.println("Group not found."); return; }

        sq.groupId = g.groupId;
        System.out.println("Assigned.");
    }

    static void assignSectionToSquadron(Scanner sc, Store st) {
        listSections(st);
        String secId = st.normId(Input.readNonEmptyStringOrBack(sc, "Section ID: "));
        if (secId == null) return;
        Section sec = st.findSection(secId);
        if (sec == null) { System.out.println("Section not found."); return; }

        listSquadrons(st);
        String sqId = st.normId(Input.readStringOrBack(sc, "Squadron ID (blank to unassign): "));
        if (sqId == null) return;

        if (sqId.isEmpty()) { sec.squadronId = ""; System.out.println("Unassigned."); return; }
        Squadron sq = st.findSquadron(sqId);
        if (sq == null) { System.out.println("Squadron not found."); return; }

        sec.squadronId = sq.squadronId;
        System.out.println("Assigned.");
    }

    static void listOrg(Store st) {
        System.out.println("\nWINGS"); listWings(st);
        System.out.println("\nGROUPS"); listGroups(st);
        System.out.println("\nSQUADRONS"); listSquadrons(st);
        System.out.println("\nSECTIONS"); listSections(st);
    }

    static void listWings(Store st) {
        if (st.wings.isEmpty()) { System.out.println("(None)"); return; }
        for (Wing w : st.wings) System.out.println(w.wingId + " | " + w.name);
    }

    static void listGroups(Store st) {
        if (st.groups.isEmpty()) { System.out.println("(None)"); return; }
        for (Group g : st.groups) System.out.println(g.groupId + " | " + g.name + " | Wing: " + (g.wingId.isEmpty() ? "UNASSIGNED" : g.wingId));
    }

    static void listSquadrons(Store st) {
        if (st.squadrons.isEmpty()) { System.out.println("(None)"); return; }
        for (Squadron s : st.squadrons) System.out.println(s.squadronId + " | " + s.name + " | Group: " + (s.groupId.isEmpty() ? "UNASSIGNED" : s.groupId));
    }

    static void listSections(Store st) {
        if (st.sections.isEmpty()) { System.out.println("(None)"); return; }
        for (Section s : st.sections) System.out.println(s.sectionId + " | " + s.name + " | Squadron: " + (s.squadronId.isEmpty() ? "UNASSIGNED" : s.squadronId));
    }

    // ============================================================
    // EMPLOYEE ACTIONS
    // ============================================================

    static void addEmployee(Scanner sc, Store st) {
        String id = st.normId(Input.readNonEmptyStringOrBack(sc, "Employee ID: "));
        if (id == null) return;
        if (st.findEmployee(id) != null) { System.out.println("Employee ID exists."); return; }

        Employee e = new Employee(id);

        e.rank = st.normText(Input.readNonEmptyStringOrBack(sc, "Rank: "));
        if (e.rank == null) return;

        e.firstName = st.normText(Input.readNonEmptyStringOrBack(sc, "First Name: "));
        if (e.firstName == null) return;

        e.lastName = st.normText(Input.readNonEmptyStringOrBack(sc, "Last Name: "));
        if (e.lastName == null) return;

        String t = Input.readNonEmptyStringOrBack(sc, "Employment Type (FULL_TIME/TRADITIONAL): ");
        if (t == null) return;
        e.type = EmploymentType.safeParse(t);

        Integer sl = Input.readIntOrBack(sc, "Skill Level (number): ");
        if (sl == null) return;
        e.skillLevel = sl;

        e.teamName = st.normText(Input.readStringOrBack(sc, "Team Name (ex: DAYS, NIGHTS, RED): "));
        if (e.teamName == null) return;

        st.employees.add(e);
        System.out.println("Added.");
    }

    static void editEmployee(Scanner sc, Store st) {
        listEmployees(st);

        String id = st.normId(Input.readNonEmptyStringOrBack(sc, "Employee ID: "));
        if (id == null) return;
        Employee e = st.findEmployee(id);
        if (e == null) { System.out.println("Employee not found."); return; }

        System.out.println("1) Rank");
        System.out.println("2) First Name");
        System.out.println("3) Last Name");
        System.out.println("4) Employment Type");
        System.out.println("5) Skill Level");
        System.out.println("6) Team Name");

        Integer f = Input.readIntOrBack(sc, "Field: ");
        if (f == null) return;

        if (f == 1) { String v = st.normText(Input.readNonEmptyStringOrBack(sc, "New Rank: ")); if (v != null) e.rank = v; }
        else if (f == 2) { String v = st.normText(Input.readNonEmptyStringOrBack(sc, "New First Name: ")); if (v != null) e.firstName = v; }
        else if (f == 3) { String v = st.normText(Input.readNonEmptyStringOrBack(sc, "New Last Name: ")); if (v != null) e.lastName = v; }
        else if (f == 4) {
            String v = Input.readNonEmptyStringOrBack(sc, "Employment Type (FULL_TIME/TRADITIONAL): ");
            if (v != null) e.type = EmploymentType.safeParse(v);
        }
        else if (f == 5) {
            Integer v = Input.readIntOrBack(sc, "New Skill Level: ");
            if (v != null) e.skillLevel = v;
        }
        else if (f == 6) {
            String v = st.normText(Input.readStringOrBack(sc, "New Team Name (blank ok): "));
            if (v != null) e.teamName = v;
        }
        else { System.out.println("Invalid field."); return; }

        System.out.println("Updated.");
    }

    static void deleteEmployee(Scanner sc, Store st) {
        listEmployees(st);

        String id = st.normId(Input.readNonEmptyStringOrBack(sc, "Employee ID: "));
        if (id == null) return;
        Employee e = st.findEmployee(id);
        if (e == null) { System.out.println("Employee not found."); return; }

        // Clear rater pointers to this employee
        for (Employee other : st.employees) {
            if (other.raterEmployeeId.equalsIgnoreCase(id)) other.raterEmployeeId = "";
        }

        // Remove employee events
        st.events.removeIf(ev -> ev.employeeId.equalsIgnoreCase(id));

        st.employees.remove(e);
        System.out.println("Deleted.");
    }

    static void listEmployees(Store st) {
        System.out.println("\nEMPLOYEES");
        if (st.employees.isEmpty()) { System.out.println("(None)"); return; }
        for (Employee e : st.employees) {
            System.out.println(e.employeeId + " | " + e.rank + " " + e.lastName + ", " + e.firstName +
                    " | " + e.type + " | Skill " + e.skillLevel +
                    " | Team: " + (e.teamName.isEmpty() ? "(blank)" : e.teamName));
        }
    }

    static void viewEmployeeDetails(Scanner sc, Store st) {
        listEmployees(st);
        String id = st.normId(Input.readNonEmptyStringOrBack(sc, "Employee ID: "));
        if (id == null) return;

        Employee e = st.findEmployee(id);
        if (e == null) { System.out.println("Employee not found."); return; }

        System.out.println("\nDETAILS: " + e.employeeId);
        System.out.println("Name: " + e.rank + " " + e.firstName + " " + e.lastName);
        System.out.println("Type: " + e.type);
        System.out.println("Skill: " + e.skillLevel);
        System.out.println("Team: " + (e.teamName.isEmpty() ? "(blank)" : e.teamName));

        if (e.raterEmployeeId.isEmpty()) System.out.println("Rater: (None)");
        else {
            Employee r = st.findEmployee(e.raterEmployeeId);
            System.out.println("Rater: " + e.raterEmployeeId + (r == null ? " (missing record)" : " (" + r.rank + " " + r.lastName + ")"));
        }

        System.out.println("\nSections:");
        if (e.sectionIds.isEmpty()) System.out.println("(None)");
        else for (String sid : e.sectionIds) System.out.println(" - " + st.formatSectionChain(sid));

        System.out.println("\nAdditional Duties:");
        if (e.dutyAssignments.isEmpty()) System.out.println("(None)");
        else for (DutyAssign a : e.dutyAssignments) System.out.println(" - " + st.formatSectionChain(a.sectionId) + " => " + a.dutyName);
    }

    static void assignEmployeeToSection(Scanner sc, Store st) {
        listEmployees(st);
        String empId = st.normId(Input.readNonEmptyStringOrBack(sc, "Employee ID: "));
        if (empId == null) return;
        Employee e = st.findEmployee(empId);
        if (e == null) { System.out.println("Employee not found."); return; }

        listSections(st);
        String secId = st.normId(Input.readNonEmptyStringOrBack(sc, "Section ID: "));
        if (secId == null) return;
        Section sec = st.findSection(secId);
        if (sec == null) { System.out.println("Section not found."); return; }

        if (st.containsIgnoreCase(e.sectionIds, secId)) { System.out.println("Already assigned."); return; }
        e.sectionIds.add(sec.sectionId);
        System.out.println("Assigned.");
    }

    static void removeEmployeeFromSection(Scanner sc, Store st) {
        listEmployees(st);
        String empId = st.normId(Input.readNonEmptyStringOrBack(sc, "Employee ID: "));
        if (empId == null) return;
        Employee e = st.findEmployee(empId);
        if (e == null) { System.out.println("Employee not found."); return; }

        if (e.sectionIds.isEmpty()) { System.out.println("Employee has no sections."); return; }

        System.out.println("Sections:");
        for (String sid : e.sectionIds) System.out.println(" - " + st.formatSectionChain(sid));

        String secId = st.normId(Input.readNonEmptyStringOrBack(sc, "Section ID to remove: "));
        if (secId == null) return;

        boolean removed = e.sectionIds.removeIf(x -> x.equalsIgnoreCase(secId));
        e.dutyAssignments.removeIf(a -> a.sectionId.equalsIgnoreCase(secId));

        if (!removed) { System.out.println("Not a member of that section."); return; }
        System.out.println("Removed.");
    }

    static void assignDutyToEmployee(Scanner sc, Store st) {
        listEmployees(st);
        String empId = st.normId(Input.readNonEmptyStringOrBack(sc, "Employee ID: "));
        if (empId == null) return;
        Employee e = st.findEmployee(empId);
        if (e == null) { System.out.println("Employee not found."); return; }

        if (e.sectionIds.isEmpty()) { System.out.println("Employee has no section memberships."); return; }

        System.out.println("Employee Sections:");
        for (String sid : e.sectionIds) System.out.println(" - " + st.formatSectionChain(sid));

        String secId = st.normId(Input.readNonEmptyStringOrBack(sc, "Section ID: "));
        if (secId == null) return;

        if (!st.containsIgnoreCase(e.sectionIds, secId)) { System.out.println("Employee is not in that section."); return; }

        Section sec = st.findSection(secId);
        if (sec == null) { System.out.println("Section not found."); return; }
        if (sec.duties.isEmpty()) { System.out.println("Section has no duties. Add in Duties menu."); return; }

        System.out.println("Duties:");
        for (DutyDefinition d : sec.duties) System.out.println(" - " + d.name + " (required: " + d.requiredCount + ")");

        String dutyName = st.normText(Input.readNonEmptyStringOrBack(sc, "Duty Name (exact): "));
        if (dutyName == null) return;

        if (!st.sectionHasDuty(secId, dutyName)) { System.out.println("Duty not defined for that section."); return; }
        if (st.employeeHasDuty(e, secId, dutyName)) { System.out.println("Already assigned."); return; }

        e.dutyAssignments.add(new DutyAssign(sec.sectionId, dutyName));
        System.out.println("Assigned.");
    }

    static void removeDutyFromEmployee(Scanner sc, Store st) {
        listEmployees(st);
        String empId = st.normId(Input.readNonEmptyStringOrBack(sc, "Employee ID: "));
        if (empId == null) return;
        Employee e = st.findEmployee(empId);
        if (e == null) { System.out.println("Employee not found."); return; }

        if (e.dutyAssignments.isEmpty()) { System.out.println("No duty assignments."); return; }

        System.out.println("Current Assignments:");
        for (DutyAssign a : e.dutyAssignments) System.out.println(" - " + st.formatSectionChain(a.sectionId) + " => " + a.dutyName);

        String secId = st.normId(Input.readNonEmptyStringOrBack(sc, "Section ID: "));
        if (secId == null) return;

        String dutyName = st.normText(Input.readNonEmptyStringOrBack(sc, "Duty Name (exact): "));
        if (dutyName == null) return;

        boolean removed = e.dutyAssignments.removeIf(a -> a.sectionId.equalsIgnoreCase(secId) && a.dutyName.equalsIgnoreCase(dutyName));
        if (!removed) { System.out.println("Not assigned."); return; }

        System.out.println("Removed.");
    }

    static void assignOrClearRater(Scanner sc, Store st) {
        listEmployees(st);

        String empId = st.normId(Input.readNonEmptyStringOrBack(sc, "Employee ID to update: "));
        if (empId == null) return;
        Employee e = st.findEmployee(empId);
        if (e == null) { System.out.println("Employee not found."); return; }

        System.out.println("Current rater: " + (e.raterEmployeeId.isEmpty() ? "(None)" : e.raterEmployeeId));
        String raterId = st.normId(Input.readStringOrBack(sc, "Rater Employee ID (blank to clear): "));
        if (raterId == null) return;

        if (raterId.isEmpty()) { e.raterEmployeeId = ""; System.out.println("Cleared."); return; }
        if (raterId.equalsIgnoreCase(empId)) { System.out.println("Cannot be own rater."); return; }
        if (st.findEmployee(raterId) == null) { System.out.println("Rater not found."); return; }

        e.raterEmployeeId = raterId;
        System.out.println("Assigned.");
    }

    static void reportDutiesByEmployee(Scanner sc, Store st) {
        listEmployees(st);
        String empId = st.normId(Input.readNonEmptyStringOrBack(sc, "Employee ID: "));
        if (empId == null) return;
        Employee e = st.findEmployee(empId);
        if (e == null) { System.out.println("Employee not found."); return; }

        System.out.println("\nDUTIES FOR " + e.rank + " " + e.lastName + ", " + e.firstName);
        if (e.dutyAssignments.isEmpty()) { System.out.println("(None)"); return; }

        for (DutyAssign a : e.dutyAssignments) {
            System.out.println(" - " + st.formatSectionChain(a.sectionId) + " => " + a.dutyName);
        }
    }

    // ============================================================
    // DUTY ACTIONS
    // ============================================================

    static void viewSectionDuties(Scanner sc, Store st) {
        listSections(st);
        String secId = st.normId(Input.readNonEmptyStringOrBack(sc, "Section ID: "));
        if (secId == null) return;
        Section sec = st.findSection(secId);
        if (sec == null) { System.out.println("Section not found."); return; }

        System.out.println("\nDUTIES FOR " + sec.sectionId + " " + sec.name);
        if (sec.duties.isEmpty()) { System.out.println("(None)"); return; }

        for (DutyDefinition d : sec.duties) {
            System.out.println(" - " + d.name + " | required: " + d.requiredCount);
        }
    }

    static void addDutyToSection(Scanner sc, Store st) {
        listSections(st);
        String secId = st.normId(Input.readNonEmptyStringOrBack(sc, "Section ID: "));
        if (secId == null) return;
        Section sec = st.findSection(secId);
        if (sec == null) { System.out.println("Section not found."); return; }

        String dutyName = st.normText(Input.readNonEmptyStringOrBack(sc, "Duty Name: "));
        if (dutyName == null) return;
        if (st.sectionHasDuty(secId, dutyName)) { System.out.println("Duty already exists."); return; }

        Integer cnt = Input.readIntOrBack(sc, "Required Count (number): ");
        if (cnt == null) return;

        sec.duties.add(new DutyDefinition(dutyName, Math.max(0, cnt)));
        System.out.println("Added.");
    }

    static void editDutyCount(Scanner sc, Store st) {
        listSections(st);
        String secId = st.normId(Input.readNonEmptyStringOrBack(sc, "Section ID: "));
        if (secId == null) return;
        Section sec = st.findSection(secId);
        if (sec == null) { System.out.println("Section not found."); return; }
        if (sec.duties.isEmpty()) { System.out.println("No duties to edit."); return; }

        for (DutyDefinition d : sec.duties) System.out.println(" - " + d.name + " (required: " + d.requiredCount + ")");
        String dutyName = st.normText(Input.readNonEmptyStringOrBack(sc, "Duty Name (exact): "));
        if (dutyName == null) return;

        DutyDefinition dd = st.findDutyDef(sec, dutyName);
        if (dd == null) { System.out.println("Duty not found."); return; }

        Integer cnt = Input.readIntOrBack(sc, "New Required Count: ");
        if (cnt == null) return;
        dd.requiredCount = Math.max(0, cnt);

        System.out.println("Updated.");
    }

    static void renameDuty(Scanner sc, Store st) {
        listSections(st);
        String secId = st.normId(Input.readNonEmptyStringOrBack(sc, "Section ID: "));
        if (secId == null) return;
        Section sec = st.findSection(secId);
        if (sec == null) { System.out.println("Section not found."); return; }
        if (sec.duties.isEmpty()) { System.out.println("No duties to rename."); return; }

        for (DutyDefinition d : sec.duties) System.out.println(" - " + d.name + " (required: " + d.requiredCount + ")");
        String oldName = st.normText(Input.readNonEmptyStringOrBack(sc, "Old Duty Name (exact): "));
        if (oldName == null) return;

        DutyDefinition dd = st.findDutyDef(sec, oldName);
        if (dd == null) { System.out.println("Duty not found."); return; }

        String newName = st.normText(Input.readNonEmptyStringOrBack(sc, "New Duty Name: "));
        if (newName == null) return;
        if (st.sectionHasDuty(secId, newName)) { System.out.println("New duty name already exists."); return; }

        dd.name = newName;

        // Update employee assignments that reference the old name
        for (Employee e : st.employees) {
            for (DutyAssign a : e.dutyAssignments) {
                if (a.sectionId.equalsIgnoreCase(secId) && a.dutyName.equalsIgnoreCase(oldName)) a.dutyName = newName;
            }
        }

        System.out.println("Renamed.");
    }

    static void deleteDuty(Scanner sc, Store st) {
        listSections(st);
        String secId = st.normId(Input.readNonEmptyStringOrBack(sc, "Section ID: "));
        if (secId == null) return;
        Section sec = st.findSection(secId);
        if (sec == null) { System.out.println("Section not found."); return; }
        if (sec.duties.isEmpty()) { System.out.println("No duties to delete."); return; }

        for (DutyDefinition d : sec.duties) System.out.println(" - " + d.name + " (required: " + d.requiredCount + ")");
        String name = st.normText(Input.readNonEmptyStringOrBack(sc, "Duty Name to delete: "));
        if (name == null) return;

        DutyDefinition dd = st.findDutyDef(sec, name);
        if (dd == null) { System.out.println("Duty not found."); return; }

        sec.duties.remove(dd);

        // Remove employee assignments for this duty
        for (Employee e : st.employees) {
            e.dutyAssignments.removeIf(a -> a.sectionId.equalsIgnoreCase(secId) && a.dutyName.equalsIgnoreCase(name));
        }

        System.out.println("Deleted.");
    }

    static void reportDutiesBySection(Scanner sc, Store st) {
        listSections(st);
        String secId = st.normId(Input.readNonEmptyStringOrBack(sc, "Section ID: "));
        if (secId == null) return;
        Section sec = st.findSection(secId);
        if (sec == null) { System.out.println("Section not found."); return; }

        System.out.println("\nDUTY REPORT FOR " + sec.sectionId + " " + sec.name);

        if (sec.duties.isEmpty()) {
            System.out.println("(No duties defined)");
            return;
        }

        for (DutyDefinition d : sec.duties) {
            List<Employee> assigned = st.getEmployeesAssignedToDuty(secId, d.name);
            System.out.println("\n" + d.name + " | required: " + d.requiredCount + " | assigned: " + assigned.size());
            if (assigned.isEmpty()) System.out.println("  (none)");
            else for (Employee e : assigned) System.out.println("  - " + e.employeeId + " " + e.rank + " " + e.lastName);
        }
    }

    // ============================================================
    // SHIFT TEMPLATE + SHIFT GENERATION
    // ============================================================

    static void createShiftTemplate(Scanner sc, Store st) {
        String id = st.normId(Input.readNonEmptyStringOrBack(sc, "Shift Template ID: "));
        if (id == null) return;
        if (st.findShift(id) != null) { System.out.println("Shift ID exists."); return; }

        String name = st.normText(Input.readNonEmptyStringOrBack(sc, "Shift Name: "));
        if (name == null) return;

        LocalTime start = Input.readTimeOrBack(sc, "Start Time: ");
        if (start == null) return;

        LocalTime end = Input.readTimeOrBack(sc, "End Time: ");
        if (end == null) return;

        ShiftPatternType patternType = chooseShiftPattern(sc);

        ShiftTemplate sh = new ShiftTemplate(id, name, start, end);
        sh.patternType = patternType;

        if (patternType == ShiftPatternType.WEEKDAY_RANGE) {
            DayOfWeek s = Input.readDayOfWeekOrBack(sc, "Work Start Day (ex Monday): ");
            if (s == null) return;
            DayOfWeek e = Input.readDayOfWeekOrBack(sc, "Work End Day (ex Friday): ");
            if (e == null) return;
            sh.weekStart = s;
            sh.weekEnd = e;
        }

        if (patternType == ShiftPatternType.ROTATION_TEAMS) {
            Integer rotLen = Input.readIntOrBack(sc, "Rotation Length Days (ex 6): ");
            if (rotLen == null) return;
            Integer block = Input.readIntOrBack(sc, "Work Block Days per Team (ex 2): ");
            if (block == null) return;

            String teams = st.normText(Input.readNonEmptyStringOrBack(sc, "Team Names (pipe-separated, ex RED|WHITE|BLUE): "));
            if (teams == null) return;

            LocalDate anchor = Input.readDateOrBack(sc, "Rotation Anchor Date (cycle start, ex 2026-02-01): ");
            if (anchor == null) return;

            sh.rotationLengthDays = Math.max(1, rotLen);
            sh.workBlockDays = Math.max(1, block);
            sh.rotationTeams = Store.splitPipe(teams);
            sh.rotationAnchorDate = anchor;

            if (sh.rotationTeams.isEmpty()) sh.rotationTeams = new ArrayList<>(Arrays.asList("TEAM1", "TEAM2", "TEAM3"));
        }

        st.shifts.add(sh);
        System.out.println("Created.");
    }

    static ShiftPatternType chooseShiftPattern(Scanner sc) {
        while (true) {
            System.out.println("\nShift Pattern Type:");
            System.out.println("1) Every Day (no pattern filtering)");
            System.out.println("2) Weekday Range (ex Monday -> Friday)");
            System.out.println("3) Rotation Teams (ex RED/WHITE/BLUE 6-day rotation)");

            Integer c = Input.readIntOrBack(sc, "Choice: ");
            if (c == null) continue;
            if (c == 1) return ShiftPatternType.EVERY_DAY;
            if (c == 2) return ShiftPatternType.WEEKDAY_RANGE;
            if (c == 3) return ShiftPatternType.ROTATION_TEAMS;
            System.out.println("Invalid choice.");
        }
    }

    static void editShiftTemplate(Scanner sc, Store st) {
        listShiftTemplates(st);

        String id = st.normId(Input.readNonEmptyStringOrBack(sc, "Shift Template ID: "));
        if (id == null) return;
        ShiftTemplate sh = st.findShift(id);
        if (sh == null) { System.out.println("Shift not found."); return; }

        System.out.println("1) Name");
        System.out.println("2) Start Time");
        System.out.println("3) End Time");
        System.out.println("4) Pattern Type & Pattern Details");

        Integer f = Input.readIntOrBack(sc, "Field: ");
        if (f == null) return;

        if (f == 1) {
            String name = st.normText(Input.readNonEmptyStringOrBack(sc, "New Name: "));
            if (name == null) return;
            sh.name = name;
        } else if (f == 2) {
            LocalTime t = Input.readTimeOrBack(sc, "New Start Time: ");
            if (t == null) return;
            sh.startTime = t;
        } else if (f == 3) {
            LocalTime t = Input.readTimeOrBack(sc, "New End Time: ");
            if (t == null) return;
            sh.endTime = t;
        } else if (f == 4) {
            ShiftPatternType pt = chooseShiftPattern(sc);
            sh.patternType = pt;

            // Reset pattern defaults
            sh.weekStart = DayOfWeek.MONDAY;
            sh.weekEnd = DayOfWeek.FRIDAY;
            sh.rotationLengthDays = 6;
            sh.workBlockDays = 2;
            sh.rotationTeams = new ArrayList<>(Arrays.asList("RED","WHITE","BLUE"));
            sh.rotationAnchorDate = LocalDate.now();

            if (pt == ShiftPatternType.WEEKDAY_RANGE) {
                DayOfWeek s = Input.readDayOfWeekOrBack(sc, "Work Start Day: ");
                if (s == null) return;
                DayOfWeek e = Input.readDayOfWeekOrBack(sc, "Work End Day: ");
                if (e == null) return;
                sh.weekStart = s;
                sh.weekEnd = e;
            }

            if (pt == ShiftPatternType.ROTATION_TEAMS) {
                Integer rotLen = Input.readIntOrBack(sc, "Rotation Length Days (ex 6): ");
                if (rotLen == null) return;
                Integer block = Input.readIntOrBack(sc, "Work Block Days per Team (ex 2): ");
                if (block == null) return;
                String teams = st.normText(Input.readNonEmptyStringOrBack(sc, "Team Names (pipe-separated): "));
                if (teams == null) return;
                LocalDate anchor = Input.readDateOrBack(sc, "Rotation Anchor Date: ");
                if (anchor == null) return;

                sh.rotationLengthDays = Math.max(1, rotLen);
                sh.workBlockDays = Math.max(1, block);
                sh.rotationTeams = Store.splitPipe(teams);
                if (sh.rotationTeams.isEmpty()) sh.rotationTeams = new ArrayList<>(Arrays.asList("TEAM1", "TEAM2", "TEAM3"));
                sh.rotationAnchorDate = anchor;
            }
        } else {
            System.out.println("Invalid field.");
            return;
        }

        System.out.println("Updated.");
    }

    static void deleteShiftTemplate(Scanner sc, Store st) {
        listShiftTemplates(st);

        String id = st.normId(Input.readNonEmptyStringOrBack(sc, "Shift Template ID: "));
        if (id == null) return;
        ShiftTemplate sh = st.findShift(id);
        if (sh == null) { System.out.println("Shift not found."); return; }

        st.shifts.remove(sh);
        System.out.println("Deleted.");
    }

    static void listShiftTemplates(Store st) {
        System.out.println("\nSHIFT TEMPLATES");
        if (st.shifts.isEmpty()) { System.out.println("(None)"); return; }

        for (ShiftTemplate sh : st.shifts) {
            System.out.println(sh.shiftId + " | " + sh.name + " | " + sh.startTime + " -> " + sh.endTime + " | Pattern: " + sh.patternType);
            if (sh.patternType == ShiftPatternType.WEEKDAY_RANGE) {
                System.out.println("   Workdays: " + sh.weekStart + " -> " + sh.weekEnd);
            }
            if (sh.patternType == ShiftPatternType.ROTATION_TEAMS) {
                System.out.println("   Rotation: len=" + sh.rotationLengthDays + " block=" + sh.workBlockDays +
                        " teams=" + String.join("|", sh.rotationTeams) + " anchor=" + sh.rotationAnchorDate);
            }
        }
    }

    static void generateShiftSchedule(Scanner sc, Store st) {
        if (st.shifts.isEmpty()) { System.out.println("No shift templates. Create one first."); return; }
        if (st.employees.isEmpty()) { System.out.println("No employees."); return; }

        listShiftTemplates(st);
        String shiftId = st.normId(Input.readNonEmptyStringOrBack(sc, "Shift Template ID: "));
        if (shiftId == null) return;
        ShiftTemplate sh = st.findShift(shiftId);
        if (sh == null) { System.out.println("Shift not found."); return; }

        listEmployees(st);
        String empId = st.normId(Input.readNonEmptyStringOrBack(sc, "Employee ID: "));
        if (empId == null) return;
        Employee e = st.findEmployee(empId);
        if (e == null) { System.out.println("Employee not found."); return; }

        LocalDate start = Input.readDateOrBack(sc, "Start Date: ");
        if (start == null) return;
        LocalDate end = Input.readDateOrBack(sc, "End Date: ");
        if (end == null) return;
        if (end.isBefore(start)) { System.out.println("End date must be >= start date."); return; }

        String teamForRotation = "";
        if (sh.patternType == ShiftPatternType.ROTATION_TEAMS) {
            // One team per employee: use employee.teamName if it matches, otherwise ask
            if (!e.teamName.isEmpty() && st.containsIgnoreCase(sh.rotationTeams, e.teamName)) {
                teamForRotation = e.teamName;
            } else {
                System.out.println("Rotation Teams: " + String.join(", ", sh.rotationTeams));
                teamForRotation = st.normText(Input.readNonEmptyStringOrBack(sc, "Team Name for this employee: "));
                if (teamForRotation == null) return;
                if (!st.containsIgnoreCase(sh.rotationTeams, teamForRotation)) {
                    System.out.println("Team name must match the shift template's rotation teams.");
                    return;
                }
            }
        }

        ShiftGenerateResult r = st.generateShiftBlocks(empId, sh, start, end, teamForRotation);

        System.out.println("Generated shift blocks: " + r.createdCount);
        if (!r.skippedConflicts.isEmpty()) {
            System.out.println("\nSkipped due to existing SHIFT overlap:");
            for (String msg : r.skippedConflicts) System.out.println(" - " + msg);
        }
    }

    static void deleteShiftBlocks(Scanner sc, Store st) {
        if (st.events.isEmpty()) { System.out.println("No events."); return; }

        listEmployees(st);
        String empId = st.normId(Input.readNonEmptyStringOrBack(sc, "Employee ID: "));
        if (empId == null) return;
        if (st.findEmployee(empId) == null) { System.out.println("Employee not found."); return; }

        LocalDate start = Input.readDateOrBack(sc, "Start Date: ");
        if (start == null) return;
        LocalDate end = Input.readDateOrBack(sc, "End Date: ");
        if (end == null) return;
        if (end.isBefore(start)) { System.out.println("End date must be >= start date."); return; }

        int before = st.events.size();

        st.events.removeIf(ev ->
                ev.type == EventType.SHIFT &&
                ev.employeeId.equalsIgnoreCase(empId) &&
                !ev.start.toLocalDate().isBefore(start) &&
                !ev.start.toLocalDate().isAfter(end));

        int after = st.events.size();
        System.out.println("Deleted SHIFT blocks: " + (before - after));
    }

    // ============================================================
    // EVENT ACTIONS
    // ============================================================

    static void createEmployeeEvent(Scanner sc, Store st) {
        if (st.employees.isEmpty()) { System.out.println("No employees."); return; }

        listEmployees(st);
        String empId = st.normId(Input.readNonEmptyStringOrBack(sc, "Employee ID: "));
        if (empId == null) return;
        Employee e = st.findEmployee(empId);
        if (e == null) { System.out.println("Employee not found."); return; }

        EventType type = chooseNonShiftEventType(sc);
        if (type == null) return;

        String title = st.normText(Input.readNonEmptyStringOrBack(sc, "Title/Notes: "));
        if (title == null) return;

        LocalDateTime start = Input.readDateTimeOrBack(sc, "Start DateTime: ");
        if (start == null) return;

        LocalDateTime end = Input.readDateTimeOrBack(sc, "End DateTime: ");
        if (end == null) return;

        if (!end.isAfter(start)) { System.out.println("End must be after start."); return; }

        ConflictCheck check = st.checkEventConflicts(empId, type, start, end, null);

        if (!check.hardConflicts.isEmpty()) {
            System.out.println("Hard conflict(s) detected:");
            for (String msg : check.hardConflicts) System.out.println(" - " + msg);
            return;
        }

        boolean hasWarnings = !check.softConflicts.isEmpty() || !check.outsideShiftWarnings.isEmpty();
        if (hasWarnings) {
            System.out.println("Warning(s):");
            for (String msg : check.softConflicts) System.out.println(" - " + msg);
            for (String msg : check.outsideShiftWarnings) System.out.println(" - " + msg);

            boolean ok = Input.confirmYesNo(sc, "Continue anyway? (y/n): ");
            if (!ok) { System.out.println("Canceled."); return; }
        }

        st.events.add(new CalendarEvent(Store.newId(), empId, type, start, end, title));
        System.out.println("Created.");
    }

    static void editEmployeeEvent(Scanner sc, Store st) {
        if (st.employees.isEmpty()) { System.out.println("No employees."); return; }

        listEmployees(st);
        String empId = st.normId(Input.readNonEmptyStringOrBack(sc, "Employee ID: "));
        if (empId == null) return;
        if (st.findEmployee(empId) == null) { System.out.println("Employee not found."); return; }

        List<CalendarEvent> events = st.getEventsForEmployee(empId, false);
        if (events.isEmpty()) { System.out.println("No employee events."); return; }

        st.printEventList(events);

        Integer idx = Input.readIntOrBack(sc, "Event # to edit: ");
        if (idx == null) return;
        if (idx < 1 || idx > events.size()) { System.out.println("Invalid selection."); return; }

        CalendarEvent ev = events.get(idx - 1);

        System.out.println("1) Type");
        System.out.println("2) Title");
        System.out.println("3) Start DateTime");
        System.out.println("4) End DateTime");

        Integer field = Input.readIntOrBack(sc, "Field: ");
        if (field == null) return;

        EventType newType = ev.type;
        String newTitle = ev.title;
        LocalDateTime newStart = ev.start;
        LocalDateTime newEnd = ev.end;

        if (field == 1) {
            EventType t = chooseNonShiftEventType(sc);
            if (t == null) return;
            newType = t;
        } else if (field == 2) {
            String t = st.normText(Input.readNonEmptyStringOrBack(sc, "New Title: "));
            if (t == null) return;
            newTitle = t;
        } else if (field == 3) {
            LocalDateTime t = Input.readDateTimeOrBack(sc, "New Start DateTime: ");
            if (t == null) return;
            newStart = t;
        } else if (field == 4) {
            LocalDateTime t = Input.readDateTimeOrBack(sc, "New End DateTime: ");
            if (t == null) return;
            newEnd = t;
        } else {
            System.out.println("Invalid field.");
            return;
        }

        if (!newEnd.isAfter(newStart)) { System.out.println("End must be after start."); return; }

        ConflictCheck check = st.checkEventConflicts(empId, newType, newStart, newEnd, ev.eventId);

        if (!check.hardConflicts.isEmpty()) {
            System.out.println("Hard conflict(s) detected:");
            for (String msg : check.hardConflicts) System.out.println(" - " + msg);
            return;
        }

        boolean hasWarnings = !check.softConflicts.isEmpty() || !check.outsideShiftWarnings.isEmpty();
        if (hasWarnings) {
            System.out.println("Warning(s):");
            for (String msg : check.softConflicts) System.out.println(" - " + msg);
            for (String msg : check.outsideShiftWarnings) System.out.println(" - " + msg);

            boolean ok = Input.confirmYesNo(sc, "Continue anyway? (y/n): ");
            if (!ok) { System.out.println("Canceled."); return; }
        }

        ev.type = newType;
        ev.title = newTitle;
        ev.start = newStart;
        ev.end = newEnd;

        System.out.println("Updated.");
    }

    static void deleteEmployeeEvent(Scanner sc, Store st) {
        if (st.employees.isEmpty()) { System.out.println("No employees."); return; }

        listEmployees(st);
        String empId = st.normId(Input.readNonEmptyStringOrBack(sc, "Employee ID: "));
        if (empId == null) return;
        if (st.findEmployee(empId) == null) { System.out.println("Employee not found."); return; }

        List<CalendarEvent> events = st.getEventsForEmployee(empId, false);
        if (events.isEmpty()) { System.out.println("No employee events."); return; }

        st.printEventList(events);

        Integer idx = Input.readIntOrBack(sc, "Event # to delete: ");
        if (idx == null) return;
        if (idx < 1 || idx > events.size()) { System.out.println("Invalid selection."); return; }

        CalendarEvent ev = events.get(idx - 1);
        st.events.removeIf(x -> x.eventId.equals(ev.eventId));

        System.out.println("Deleted.");
    }

    static void listEmployeeEvents(Scanner sc, Store st) {
        if (st.employees.isEmpty()) { System.out.println("No employees."); return; }

        listEmployees(st);
        String empId = st.normId(Input.readNonEmptyStringOrBack(sc, "Employee ID: "));
        if (empId == null) return;
        if (st.findEmployee(empId) == null) { System.out.println("Employee not found."); return; }

        LocalDate start = Input.readDateOrBack(sc, "Start Date: ");
        if (start == null) return;
        LocalDate end = Input.readDateOrBack(sc, "End Date: ");
        if (end == null) return;
        if (end.isBefore(start)) { System.out.println("End date must be >= start date."); return; }

        List<CalendarEvent> list = st.getEventsForEmployee(empId, true);
        list.removeIf(ev -> ev.start.toLocalDate().isBefore(start) || ev.start.toLocalDate().isAfter(end));

        if (list.isEmpty()) { System.out.println("(None)"); return; }

        st.printEventList(list);
    }

    static void createGlobalDayEvent(Scanner sc, Store st, EventType type) {
        LocalDate d = Input.readDateOrBack(sc, "Date: ");
        if (d == null) return;

        // Global events are stored with employeeId "*"
        LocalDateTime start = d.atStartOfDay();
        LocalDateTime end = d.plusDays(1).atStartOfDay();

        // Allow duplicates? Usually no.
        boolean exists = st.events.stream().anyMatch(ev ->
                ev.employeeId.equals("*") &&
                ev.type == type &&
                ev.start.toLocalDate().equals(d)
        );
        if (exists) { System.out.println("That day is already set."); return; }

        st.events.add(new CalendarEvent(Store.newId(), "*", type, start, end, type.toString()));
        System.out.println("Created.");
    }

    static EventType chooseNonShiftEventType(Scanner sc) {
        // Excludes SHIFT because shift blocks come from shift scheduling
        List<EventType> allowed = Arrays.asList(
                EventType.APPOINTMENT,
                EventType.TRAINING,
                EventType.TDY,
                EventType.LEAVE,
                EventType.IN_PROCESSING,
                EventType.OUT_PROCESSING,
                EventType.ORDERS,
                EventType.DEPLOYMENT,
                EventType.OTHER
        );

        while (true) {
            System.out.println("\nEvent Type:");
            for (int i = 0; i < allowed.size(); i++) {
                System.out.println((i + 1) + ") " + allowed.get(i));
            }

            Integer c = Input.readIntOrBack(sc, "Choice: ");
            if (c == null) return null;

            if (c >= 1 && c <= allowed.size()) return allowed.get(c - 1);
            System.out.println("Invalid choice.");
        }
    }

    // ============================================================
    // VIEWS
    // ============================================================

    static void viewDaily(Scanner sc, Store st) {
        LocalDate date = Input.readDateOrBack(sc, "Date (ex 2026-02-01): ");
        if (date == null) return;

        boolean holiday = HolidayRules.isFederalHolidayObserved(date);

        System.out.println("\n=== DAILY VIEW: " + date + (holiday ? " (HOLIDAY)" : "") + " ===");

        // Drill indicators
        boolean drill = st.hasGlobalDayEvent(date, EventType.DRILL_DAY);
        boolean altDrill = st.hasGlobalDayEvent(date, EventType.ALT_DRILL_DAY);
        if (drill) System.out.println("DRILL DAY");
        if (altDrill) System.out.println("ALT DRILL DAY");

        if (st.employees.isEmpty()) { System.out.println("(No employees)"); return; }

        for (Employee e : st.employees) {
            EmployeeDaySummary sum = st.buildEmployeeDaySummary(e.employeeId, date);

            System.out.println("\n" + e.employeeId + " | " + e.rank + " " + e.lastName + ", " + e.firstName +
                    " | " + e.type +
                    " | Team: " + (e.teamName.isEmpty() ? "(blank)" : e.teamName));

            System.out.println("Status: " + sum.availabilityStatus);

            if (!sum.shiftBlocks.isEmpty()) {
                System.out.println("Shift:");
                for (CalendarEvent sh : sum.shiftBlocks) {
                    System.out.println(" - " + sh.start.toLocalTime() + " -> " + sh.end.toLocalTime() + " (" + sh.title + ")");
                }
            } else {
                System.out.println("Shift: (none)");
            }

            if (!sum.otherEvents.isEmpty()) {
                System.out.println("Events:");
                for (CalendarEvent ev : sum.otherEvents) {
                    System.out.println(" - " + ev.type + " | " + ev.start.toLocalTime() + " -> " + ev.end.toLocalTime() + " | " + ev.title);
                }
            } else {
                System.out.println("Events: (none)");
            }
        }
    }

    static void viewWeekly(Scanner sc, Store st) {
        LocalDate start = Input.readDateOrBack(sc, "Week Start Date (any day): ");
        if (start == null) return;

        // Normalize to Monday for display
        LocalDate monday = start.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate sunday = monday.plusDays(6);

        System.out.println("\n=== WEEKLY VIEW: " + monday + " to " + sunday + " ===");
        if (st.employees.isEmpty()) { System.out.println("(No employees)"); return; }

        for (Employee e : st.employees) {
            System.out.println("\n" + e.employeeId + " | " + e.rank + " " + e.lastName + " | " + e.type + " | Team: " + (e.teamName.isEmpty() ? "(blank)" : e.teamName));
            for (int i = 0; i < 7; i++) {
                LocalDate d = monday.plusDays(i);
                EmployeeDaySummary sum = st.buildEmployeeDaySummary(e.employeeId, d);

                String hol = HolidayRules.isFederalHolidayObserved(d) ? " HOL" : "";
                System.out.println(d.getDayOfWeek() + " " + d + hol + " | " + sum.availabilityStatus + " | shifts: " + sum.shiftBlocks.size() + " | events: " + sum.otherEvents.size());
            }
        }
    }

    static void viewMonthly(Scanner sc, Store st) {
        Integer y = Input.readIntOrBack(sc, "Year (ex 2026): ");
        if (y == null) return;
        Integer m = Input.readIntOrBack(sc, "Month (1-12): ");
        if (m == null) return;

        YearMonth ym;
        try { ym = YearMonth.of(y, m); }
        catch (Exception ex) { System.out.println("Invalid year/month."); return; }

        LocalDate first = ym.atDay(1);
        LocalDate last = ym.atEndOfMonth();

        System.out.println("\n=== MONTHLY CALENDAR SUMMARY: " + ym + " ===");
        System.out.println("Legend: S=# scheduled shifts, A=# unavailable (leave/tdy/deployment), D=drill, H=holiday");

        LocalDate cursor = first.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY));
        LocalDate endGrid = last.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY));

        System.out.println("Sun | Mon | Tue | Wed | Thu | Fri | Sat");
        while (!cursor.isAfter(endGrid)) {
            StringBuilder row = new StringBuilder();
            for (int i = 0; i < 7; i++) {
                LocalDate d = cursor.plusDays(i);

                int scheduled = st.countEmployeesScheduled(d);
                int unavailable = st.countEmployeesUnavailable(d);

                boolean drill = st.hasGlobalDayEvent(d, EventType.DRILL_DAY);
                boolean alt = st.hasGlobalDayEvent(d, EventType.ALT_DRILL_DAY);
                boolean hol = HolidayRules.isFederalHolidayObserved(d);

                String flags = "";
                if (drill || alt) flags += "D";
                if (hol) flags += "H";

                String cell = String.format("%2d S%02d A%02d %2s", d.getDayOfMonth(), scheduled, unavailable, flags);
                if (d.getMonth() != ym.getMonth()) cell = "   (prev/next)";
                row.append(cell);
                if (i < 6) row.append(" | ");
            }
            System.out.println(row);
            cursor = cursor.plusWeeks(1);
        }
    }

    static void viewHourlyEmployee(Scanner sc, Store st) {
        if (st.employees.isEmpty()) { System.out.println("No employees."); return; }
        listEmployees(st);

        String empId = st.normId(Input.readNonEmptyStringOrBack(sc, "Employee ID: "));
        if (empId == null) return;
        if (st.findEmployee(empId) == null) { System.out.println("Employee not found."); return; }

        LocalDate date = Input.readDateOrBack(sc, "Date: ");
        if (date == null) return;

        List<CalendarEvent> list = st.getEventsForEmployeeOnDate(empId, date, true);

        System.out.println("\n=== HOURLY VIEW: " + empId + " on " + date + " ===");
        if (list.isEmpty()) { System.out.println("(No shifts/events)"); return; }

        // Show each event as a block first
        for (CalendarEvent ev : list) {
            System.out.println(ev.type + " | " + ev.start.toLocalTime() + " -> " + ev.end.toLocalTime() + " | " + ev.title);
        }

        // Then show a simple per-hour timeline
        System.out.println("\nHourly timeline (00-23):");
        for (int h = 0; h < 24; h++) {
            LocalDateTime hourStart = date.atTime(h, 0);
            LocalDateTime hourEnd = hourStart.plusHours(1);

            List<CalendarEvent> hits = new ArrayList<>();
            for (CalendarEvent ev : list) {
                if (Store.overlaps(hourStart, hourEnd, ev.start, ev.end)) hits.add(ev);
            }

            String label = hits.isEmpty() ? "" : hits.get(0).type.toString();
            System.out.println(String.format("%02d:00 - %02d:00 | %s", h, (h + 1) % 24, label));
        }
    }

    static void viewAvailabilityDashboard(Scanner sc, Store st) {
        LocalDate start = Input.readDateOrBack(sc, "Start Date: ");
        if (start == null) return;
        LocalDate end = Input.readDateOrBack(sc, "End Date: ");
        if (end == null) return;
        if (end.isBefore(start)) { System.out.println("End date must be >= start date."); return; }

        System.out.println("\n=== AVAILABILITY DASHBOARD: " + start + " to " + end + " ===");

        if (st.employees.isEmpty()) { System.out.println("(No employees)"); return; }

        long days = ChronoUnit.DAYS.between(start, end) + 1;

        for (Employee e : st.employees) {
            int availableDays = 0;
            for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
                EmployeeDaySummary sum = st.buildEmployeeDaySummary(e.employeeId, d);
                if (sum.availabilityStatus == AvailabilityStatus.AVAILABLE) availableDays++;
            }

            double pct = (days == 0) ? 0 : (100.0 * availableDays / days);
            System.out.println(e.employeeId + " " + e.rank + " " + e.lastName + " | Available " + availableDays + "/" + days + " (" + String.format(Locale.US, "%.1f", pct) + "%)");
        }
    }
}

// ============================================================
// DOMAIN TYPES
// ============================================================

enum EmploymentType {
    FULL_TIME, TRADITIONAL;

    static EmploymentType safeParse(String s) {
        if (s == null) return FULL_TIME;
        try { return EmploymentType.valueOf(s.trim().toUpperCase(Locale.US)); }
        catch (Exception ex) { return FULL_TIME; }
    }
}

enum EventType {
    SHIFT,
    APPOINTMENT,
    TRAINING,
    TDY,
    LEAVE,
    IN_PROCESSING,
    OUT_PROCESSING,
    ORDERS,
    DEPLOYMENT,
    DRILL_DAY,
    ALT_DRILL_DAY,
    OTHER
}

enum ShiftPatternType {
    EVERY_DAY,
    WEEKDAY_RANGE,
    ROTATION_TEAMS
}

enum AvailabilityStatus {
    AVAILABLE,
    UNAVAILABLE,
    NOT_SCHEDULED,
    TRADITIONAL_NOT_DRILL
}

// ============================================================
// ORG DATA
// ============================================================

class Wing {
    String wingId;
    String name;
    Wing(String id, String name) { this.wingId = id; this.name = name; }
}

class Group {
    String groupId;
    String name;
    String wingId = "";
    Group(String id, String name) { this.groupId = id; this.name = name; }
}

class Squadron {
    String squadronId;
    String name;
    String groupId = "";
    Squadron(String id, String name) { this.squadronId = id; this.name = name; }
}

class DutyDefinition {
    String name;
    int requiredCount;
    DutyDefinition(String name, int requiredCount) { this.name = name; this.requiredCount = requiredCount; }
}

class Section {
    String sectionId;
    String name;
    String squadronId = "";
    ArrayList<DutyDefinition> duties = new ArrayList<>();
    Section(String id, String name) { this.sectionId = id; this.name = name; }
}

// ============================================================
// EMPLOYEE + DUTIES
// ============================================================

class DutyAssign {
    String sectionId;
    String dutyName;
    DutyAssign(String sectionId, String dutyName) { this.sectionId = sectionId; this.dutyName = dutyName; }
}

class Employee {
    String employeeId;
    String rank = "";
    String firstName = "";
    String lastName = "";
    EmploymentType type = EmploymentType.FULL_TIME;
    int skillLevel = 0;

    // Team name used for rotations (example: RED, WHITE, BLUE)
    String teamName = "";

    // Rater relationship (stores employeeId of rater)
    String raterEmployeeId = "";

    // Section memberships (employee can be assigned to multiple sections)
    ArrayList<String> sectionIds = new ArrayList<>();

    // Duty assignments (each assignment is scoped to a Section)
    ArrayList<DutyAssign> dutyAssignments = new ArrayList<>();

    Employee(String id) { this.employeeId = id; }
}

// ============================================================
// SHIFT TEMPLATE + EVENT DATA
// ============================================================

class ShiftTemplate {
    String shiftId;
    String name;
    LocalTime startTime;
    LocalTime endTime;

    ShiftPatternType patternType = ShiftPatternType.EVERY_DAY;

    // Weekday range pattern
    DayOfWeek weekStart = DayOfWeek.MONDAY;
    DayOfWeek weekEnd = DayOfWeek.FRIDAY;

    // Rotation pattern (example: 6-day cycle; 3 teams; 2 days each)
    int rotationLengthDays = 6;
    int workBlockDays = 2;
    ArrayList<String> rotationTeams = new ArrayList<>(Arrays.asList("RED","WHITE","BLUE"));
    LocalDate rotationAnchorDate = LocalDate.now();

    ShiftTemplate(String id, String name, LocalTime start, LocalTime end) {
        this.shiftId = id;
        this.name = name;
        this.startTime = start;
        this.endTime = end;
    }

    boolean isWorkday(LocalDate date, String teamName) {
        if (patternType == ShiftPatternType.EVERY_DAY) return true;

        if (patternType == ShiftPatternType.WEEKDAY_RANGE) {
            int d = date.getDayOfWeek().getValue();
            int s = weekStart.getValue();
            int e = weekEnd.getValue();

            if (s <= e) return d >= s && d <= e;
            return d >= s || d <= e; // wrap-around range
        }

        if (patternType == ShiftPatternType.ROTATION_TEAMS) {
            if (rotationTeams.isEmpty()) return true;
            int teamIndex = Store.indexOfIgnoreCase(rotationTeams, teamName);
            if (teamIndex < 0) return false;

            long days = ChronoUnit.DAYS.between(rotationAnchorDate, date);
            int cycleDay = (int) Math.floorMod(days, rotationLengthDays);

            int start = teamIndex * workBlockDays;
            int end = start + workBlockDays - 1;

            return cycleDay >= start && cycleDay <= end;
        }

        return true;
    }
}

class CalendarEvent {
    String eventId;
    String employeeId; // "*" for global day markers
    EventType type;
    LocalDateTime start;
    LocalDateTime end;
    String title;

    CalendarEvent(String id, String employeeId, EventType type, LocalDateTime start, LocalDateTime end, String title) {
        this.eventId = id;
        this.employeeId = employeeId;
        this.type = type;
        this.start = start;
        this.end = end;
        this.title = title;
    }
}

// ============================================================
// CONFLICT CHECK TYPES
// ============================================================

class ConflictCheck {
    ArrayList<String> hardConflicts = new ArrayList<>();
    ArrayList<String> softConflicts = new ArrayList<>();
    ArrayList<String> outsideShiftWarnings = new ArrayList<>();
}

class ShiftGenerateResult {
    int createdCount = 0;
    ArrayList<String> skippedConflicts = new ArrayList<>();
}

// ============================================================
// STORE
// ============================================================
// Responsibilities:
// - Hold all in-memory data lists
// - Find/search helpers
// - CSV load/save
// - Scheduling logic (shift generation, conflict checks, views)
// ============================================================
class Store {

    // --------------------------
    // In-memory collections
    // --------------------------
    ArrayList<Wing> wings = new ArrayList<>();
    ArrayList<Group> groups = new ArrayList<>();
    ArrayList<Squadron> squadrons = new ArrayList<>();
    ArrayList<Section> sections = new ArrayList<>();
    ArrayList<Employee> employees = new ArrayList<>();

    ArrayList<ShiftTemplate> shifts = new ArrayList<>();
    ArrayList<CalendarEvent> events = new ArrayList<>();

    // --------------------------
    // CSV file names
    // --------------------------
    final String WINGS = "wings.csv";
    final String GROUPS = "groups.csv";
    final String SQUADS = "squadrons.csv";
    final String SECTS = "sections.csv";
    final String EMPS = "employees.csv";
    final String SHIFTS = "shifts.csv";
    final String EVENTS = "events.csv";

    // --------------------------
    // ID + Text normalization
    // --------------------------
    String normId(String s) {
        if (s == null) return null;
        String t = s.trim();
        if (t.isEmpty()) return "";
        return t.replaceAll("\\s+", "").toUpperCase(Locale.US);
    }

    String normText(String s) {
        if (s == null) return null;
        String t = s.trim();
        // Remove characters that break CSV or pipe encodings
        t = t.replace(",", " ");
        t = t.replace("|", "/");
        t = t.replace("\n", " ").replace("\r", " ");
        return t.trim();
    }

    static String newId() {
        return UUID.randomUUID().toString();
    }

    // --------------------------
    // Find helpers
    // --------------------------
    Wing findWing(String id) { for (Wing w : wings) if (w.wingId.equalsIgnoreCase(id)) return w; return null; }
    Group findGroup(String id) { for (Group g : groups) if (g.groupId.equalsIgnoreCase(id)) return g; return null; }
    Squadron findSquadron(String id) { for (Squadron s : squadrons) if (s.squadronId.equalsIgnoreCase(id)) return s; return null; }
    Section findSection(String id) { for (Section s : sections) if (s.sectionId.equalsIgnoreCase(id)) return s; return null; }
    Employee findEmployee(String id) { for (Employee e : employees) if (e.employeeId.equalsIgnoreCase(id)) return e; return null; }
    ShiftTemplate findShift(String id) { for (ShiftTemplate s : shifts) if (s.shiftId.equalsIgnoreCase(id)) return s; return null; }

    // --------------------------
    // Duty helpers
    // --------------------------
    DutyDefinition findDutyDef(Section sec, String dutyName) {
        for (DutyDefinition d : sec.duties) if (d.name.equalsIgnoreCase(dutyName)) return d;
        return null;
    }

    boolean sectionHasDuty(String sectionId, String dutyName) {
        Section sec = findSection(sectionId);
        if (sec == null) return false;
        return findDutyDef(sec, dutyName) != null;
    }

    boolean employeeHasDuty(Employee e, String sectionId, String dutyName) {
        for (DutyAssign a : e.dutyAssignments) {
            if (a.sectionId.equalsIgnoreCase(sectionId) && a.dutyName.equalsIgnoreCase(dutyName)) return true;
        }
        return false;
    }

    List<Employee> getEmployeesAssignedToDuty(String sectionId, String dutyName) {
        ArrayList<Employee> out = new ArrayList<>();
        for (Employee e : employees) {
            for (DutyAssign a : e.dutyAssignments) {
                if (a.sectionId.equalsIgnoreCase(sectionId) && a.dutyName.equalsIgnoreCase(dutyName)) { out.add(e); break; }
            }
        }
        return out;
    }

    // --------------------------
    // Common list helpers
    // --------------------------
    boolean containsIgnoreCase(List<String> list, String value) {
        for (String s : list) if (s.equalsIgnoreCase(value)) return true;
        return false;
    }

    static int indexOfIgnoreCase(List<String> list, String value) {
        if (value == null) return -1;
        for (int i = 0; i < list.size(); i++) if (list.get(i).equalsIgnoreCase(value)) return i;
        return -1;
    }

    // --------------------------
    // Organization chain formatting
    // --------------------------
    String formatSectionChain(String sectionId) {
        Section sec = findSection(sectionId);
        if (sec == null) return sectionId + " (missing section)";

        String squadPart = "UNASSIGNED";
        String groupPart = "UNASSIGNED";
        String wingPart = "UNASSIGNED";

        if (!sec.squadronId.isEmpty()) {
            Squadron sq = findSquadron(sec.squadronId);
            if (sq != null) {
                squadPart = sq.squadronId + " " + sq.name;
                if (!sq.groupId.isEmpty()) {
                    Group g = findGroup(sq.groupId);
                    if (g != null) {
                        groupPart = g.groupId + " " + g.name;
                        if (!g.wingId.isEmpty()) {
                            Wing w = findWing(g.wingId);
                            if (w != null) wingPart = w.wingId + " " + w.name;
                        }
                    }
                }
            }
        }

        return sec.sectionId + " " + sec.name + " | Sq: " + squadPart + " | Gp: " + groupPart + " | Wg: " + wingPart;
    }

    // ============================================================
    // SHIFT BLOCK GENERATION
    // ============================================================

    ShiftGenerateResult generateShiftBlocks(String employeeId, ShiftTemplate sh, LocalDate start, LocalDate end, String teamForRotation) {
        ShiftGenerateResult r = new ShiftGenerateResult();

        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            String teamToUse = teamForRotation == null ? "" : teamForRotation;
            boolean workday = sh.isWorkday(d, teamToUse);

            if (!workday) continue;

            LocalDateTime sdt = d.atTime(sh.startTime);
            LocalDateTime edt = d.atTime(sh.endTime);
            if (!edt.isAfter(sdt)) edt = edt.plusDays(1);

            // SHIFT vs SHIFT is a hard conflict; skip if already scheduled
            boolean shiftOverlap = false;
            for (CalendarEvent existing : events) {
                if (!existing.employeeId.equalsIgnoreCase(employeeId)) continue;
                if (existing.type != EventType.SHIFT) continue;

                if (overlaps(sdt, edt, existing.start, existing.end)) { shiftOverlap = true; break; }
            }

            if (shiftOverlap) {
                r.skippedConflicts.add(d + " " + sh.name);
                continue;
            }

            String title = sh.name;
            if (sh.patternType == ShiftPatternType.ROTATION_TEAMS && !teamToUse.isEmpty()) title += " (" + teamToUse + ")";

            events.add(new CalendarEvent(newId(), employeeId, EventType.SHIFT, sdt, edt, title));
            r.createdCount++;
        }

        return r;
    }

    // ============================================================
    // EVENT CONFLICT CHECKING
    // ============================================================

    static boolean overlaps(LocalDateTime aStart, LocalDateTime aEnd, LocalDateTime bStart, LocalDateTime bEnd) {
        return aStart.isBefore(bEnd) && bStart.isBefore(aEnd);
    }

    static final EnumSet<EventType> HARD_BLOCK_TYPES = EnumSet.of(
            EventType.LEAVE,
            EventType.TDY,
            EventType.DEPLOYMENT
    );

    // Returns:
    // - hardConflicts: blocks save
    // - softConflicts: warning; allow override
    // - outsideShiftWarnings: warning; allow override
    ConflictCheck checkEventConflicts(String employeeId, EventType newType, LocalDateTime start, LocalDateTime end, String ignoreEventId) {
        ConflictCheck out = new ConflictCheck();

        // 1) Overlap against other NON-SHIFT events
        for (CalendarEvent ev : events) {
            if (!ev.employeeId.equalsIgnoreCase(employeeId)) continue;
            if (ev.type == EventType.SHIFT) continue;
            if (ev.employeeId.equals("*")) continue; // global markers don't conflict
            if (ignoreEventId != null && ev.eventId.equals(ignoreEventId)) continue;

            if (!overlaps(start, end, ev.start, ev.end)) continue;

            String msg = ev.type + " (" + ev.start + " -> " + ev.end + "): " + ev.title;

            boolean hard = HARD_BLOCK_TYPES.contains(newType) || HARD_BLOCK_TYPES.contains(ev.type);
            if (hard) out.hardConflicts.add(msg);
            else out.softConflicts.add(msg);
        }

        // 2) Check if outside shift hours (only a warning)
        //    If there is NO overlapping SHIFT block during this event window, warn.
        boolean hasAnyShiftOverlap = false;
        for (CalendarEvent ev : events) {
            if (!ev.employeeId.equalsIgnoreCase(employeeId)) continue;
            if (ev.type != EventType.SHIFT) continue;
            if (overlaps(start, end, ev.start, ev.end)) { hasAnyShiftOverlap = true; break; }
        }
        if (!hasAnyShiftOverlap) {
            out.outsideShiftWarnings.add("Event does not overlap any assigned shift block (outside normal duty hours / off day).");
        }

        return out;
    }

    // ============================================================
    // EVENT QUERIES
    // ============================================================

    List<CalendarEvent> getEventsForEmployee(String employeeId, boolean includeShift) {
        ArrayList<CalendarEvent> out = new ArrayList<>();
        for (CalendarEvent ev : events) {
            if (!ev.employeeId.equalsIgnoreCase(employeeId)) continue;
            if (!includeShift && ev.type == EventType.SHIFT) continue;
            if (ev.type == EventType.DRILL_DAY || ev.type == EventType.ALT_DRILL_DAY) continue;
            out.add(ev);
        }
        out.sort(Comparator.comparing(a -> a.start));
        return out;
    }

    List<CalendarEvent> getEventsForEmployeeOnDate(String employeeId, LocalDate date, boolean includeShift) {
        ArrayList<CalendarEvent> out = new ArrayList<>();
        for (CalendarEvent ev : events) {
            if (!ev.employeeId.equalsIgnoreCase(employeeId)) continue;
            if (!includeShift && ev.type == EventType.SHIFT) continue;

            // event intersects date if any part overlaps [date 00:00, date+1 00:00)
            LocalDateTime dayStart = date.atStartOfDay();
            LocalDateTime dayEnd = date.plusDays(1).atStartOfDay();

            if (overlaps(dayStart, dayEnd, ev.start, ev.end)) out.add(ev);
        }
        out.sort(Comparator.comparing(a -> a.start));
        return out;
    }

    void printEventList(List<CalendarEvent> list) {
        int i = 1;
        for (CalendarEvent ev : list) {
            System.out.println(i + ") " + ev.type + " | " + ev.start + " -> " + ev.end + " | " + ev.title);
            i++;
        }
    }

    boolean hasGlobalDayEvent(LocalDate date, EventType type) {
        for (CalendarEvent ev : events) {
            if (!ev.employeeId.equals("*")) continue;
            if (ev.type != type) continue;
            if (ev.start.toLocalDate().equals(date)) return true;
        }
        return false;
    }

    // ============================================================
    // DAILY SUMMARY / AVAILABILITY LOGIC
    // ============================================================

    EmployeeDaySummary buildEmployeeDaySummary(String employeeId, LocalDate date) {
        Employee e = findEmployee(employeeId);
        EmployeeDaySummary sum = new EmployeeDaySummary();

        if (e == null) return sum;

        List<CalendarEvent> all = getEventsForEmployeeOnDate(employeeId, date, true);

        for (CalendarEvent ev : all) {
            if (ev.type == EventType.SHIFT) sum.shiftBlocks.add(ev);
            else if (ev.type != EventType.DRILL_DAY && ev.type != EventType.ALT_DRILL_DAY) sum.otherEvents.add(ev);
        }

        boolean drill = hasGlobalDayEvent(date, EventType.DRILL_DAY) || hasGlobalDayEvent(date, EventType.ALT_DRILL_DAY);

        // Unavailable if a hard-blocking event is present on that day
        boolean hasHardBlock = false;
        for (CalendarEvent ev : sum.otherEvents) {
            if (HARD_BLOCK_TYPES.contains(ev.type)) { hasHardBlock = true; break; }
        }

        if (hasHardBlock) {
            sum.availabilityStatus = AvailabilityStatus.UNAVAILABLE;
            return sum;
        }

        if (e.type == EmploymentType.TRADITIONAL && !drill) {
            // Traditionals are considered not available unless drill day is marked.
            sum.availabilityStatus = AvailabilityStatus.TRADITIONAL_NOT_DRILL;
            return sum;
        }

        if (sum.shiftBlocks.isEmpty()) {
            sum.availabilityStatus = AvailabilityStatus.NOT_SCHEDULED;
            return sum;
        }

        sum.availabilityStatus = AvailabilityStatus.AVAILABLE;
        return sum;
    }

    int countEmployeesScheduled(LocalDate date) {
        int c = 0;
        for (Employee e : employees) {
            EmployeeDaySummary s = buildEmployeeDaySummary(e.employeeId, date);
            if (!s.shiftBlocks.isEmpty()) c++;
        }
        return c;
    }

    int countEmployeesUnavailable(LocalDate date) {
        int c = 0;
        for (Employee e : employees) {
            EmployeeDaySummary s = buildEmployeeDaySummary(e.employeeId, date);
            if (s.availabilityStatus == AvailabilityStatus.UNAVAILABLE) c++;
        }
        return c;
    }

    // ============================================================
    // LOAD / SAVE
    // ============================================================

    void loadAll() {
        ensureFileExists(WINGS);
        ensureFileExists(GROUPS);
        ensureFileExists(SQUADS);
        ensureFileExists(SECTS);
        ensureFileExists(EMPS);
        ensureFileExists(SHIFTS);
        ensureFileExists(EVENTS);

        loadWings();
        loadGroups();
        loadSquadrons();
        loadSections();
        loadEmployees();
        loadShifts();
        loadEvents();
        reconcile();
    }

    void saveAll() {
        saveWings();
        saveGroups();
        saveSquadrons();
        saveSections();
        saveEmployees();
        saveShifts();
        saveEvents();
    }

    void ensureFileExists(String file) {
        File f = new File(file);
        if (f.exists()) return;

        try (BufferedWriter bw = new BufferedWriter(new FileWriter(file))) {
            // Create empty file
        } catch (Exception ignored) {}
    }

    void reconcile() {
        // Remove references to missing org records
        for (Employee e : employees) {
            e.sectionIds.removeIf(sid -> findSection(sid) == null);
            e.dutyAssignments.removeIf(a -> findSection(a.sectionId) == null);
            e.dutyAssignments.removeIf(a -> !containsIgnoreCase(e.sectionIds, a.sectionId));
            e.dutyAssignments.removeIf(a -> !sectionHasDuty(a.sectionId, a.dutyName));

            if (!e.raterEmployeeId.isEmpty() && findEmployee(e.raterEmployeeId) == null) e.raterEmployeeId = "";
            if (e.raterEmployeeId.equalsIgnoreCase(e.employeeId)) e.raterEmployeeId = "";
        }

        // Remove non-existing employees from events
        events.removeIf(ev -> !ev.employeeId.equals("*") && findEmployee(ev.employeeId) == null);
    }

    // --------------------------
    // CSV encode/decode helpers
    // --------------------------

    static ArrayList<String[]> readCsv(String file) {
        ArrayList<String[]> rows = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                rows.add(line.split(",", -1));
            }
        } catch (Exception ignored) {}
        return rows;
    }

    static void writeCsv(String file, ArrayList<String[]> rows) {
        try (BufferedWriter bw = new BufferedWriter(new FileWriter(file))) {
            for (String[] r : rows) {
                for (int i = 0; i < r.length; i++) {
                    bw.write(cleanCsv(r[i]));
                    if (i < r.length - 1) bw.write(",");
                }
                bw.newLine();
            }
        } catch (Exception ignored) {}
    }

    static String cleanCsv(String s) {
        if (s == null) return "";
        String t = s.trim().replace(",", " ").replace("\n", " ").replace("\r", " ");
        return t;
    }

    static String joinPipe(List<String> list) {
        if (list == null || list.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            sb.append(cleanCsv(list.get(i)));
            if (i < list.size() - 1) sb.append("|");
        }
        return sb.toString();
    }

    static ArrayList<String> splitPipe(String s) {
        ArrayList<String> out = new ArrayList<>();
        if (s == null) return out;
        String t = s.trim();
        if (t.isEmpty()) return out;

        for (String p : t.split("\\|", -1)) {
            String v = p.trim();
            if (!v.isEmpty()) out.add(v);
        }
        return out;
    }

    static String encodeDuties(List<DutyDefinition> duties) {
        if (duties == null || duties.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < duties.size(); i++) {
            DutyDefinition d = duties.get(i);
            sb.append(cleanCsv(d.name)).append(":").append(d.requiredCount);
            if (i < duties.size() - 1) sb.append("|");
        }
        return sb.toString();
    }

    static ArrayList<DutyDefinition> decodeDuties(String s) {
        ArrayList<DutyDefinition> out = new ArrayList<>();
        if (s == null) return out;
        String t = s.trim();
        if (t.isEmpty()) return out;

        for (String item : t.split("\\|", -1)) {
            String x = item.trim();
            if (x.isEmpty()) continue;

            String[] parts = x.split(":", -1);
            String name = parts[0].trim();
            int cnt = 1;
            if (parts.length >= 2) {
                try { cnt = Integer.parseInt(parts[1].trim()); }
                catch (Exception ignored) {}
            }
            if (!name.isEmpty()) out.add(new DutyDefinition(name, cnt));
        }
        return out;
    }

    static String encodeShiftTeams(List<String> teams) {
        return joinPipe(teams);
    }

    // --------------------------
    // Load/Save: Org
    // --------------------------

    void loadWings() {
        wings.clear();
        for (String[] r : readCsv(WINGS)) {
            if (r.length >= 2) wings.add(new Wing(r[0].trim(), r[1].trim()));
        }
    }

    void saveWings() {
        ArrayList<String[]> rows = new ArrayList<>();
        for (Wing w : wings) rows.add(new String[]{w.wingId, w.name});
        writeCsv(WINGS, rows);
    }

    void loadGroups() {
        groups.clear();
        for (String[] r : readCsv(GROUPS)) {
            if (r.length >= 2) {
                Group g = new Group(r[0].trim(), r[1].trim());
                if (r.length >= 3) g.wingId = r[2].trim();
                groups.add(g);
            }
        }
    }

    void saveGroups() {
        ArrayList<String[]> rows = new ArrayList<>();
        for (Group g : groups) rows.add(new String[]{g.groupId, g.name, g.wingId});
        writeCsv(GROUPS, rows);
    }

    void loadSquadrons() {
        squadrons.clear();
        for (String[] r : readCsv(SQUADS)) {
            if (r.length >= 2) {
                Squadron s = new Squadron(r[0].trim(), r[1].trim());
                if (r.length >= 3) s.groupId = r[2].trim();
                squadrons.add(s);
            }
        }
    }

    void saveSquadrons() {
        ArrayList<String[]> rows = new ArrayList<>();
        for (Squadron s : squadrons) rows.add(new String[]{s.squadronId, s.name, s.groupId});
        writeCsv(SQUADS, rows);
    }

    void loadSections() {
        sections.clear();
        for (String[] r : readCsv(SECTS)) {
            if (r.length >= 2) {
                Section s = new Section(r[0].trim(), r[1].trim());
                if (r.length >= 3) s.squadronId = r[2].trim();
                if (r.length >= 4) s.duties = decodeDuties(r[3]);
                sections.add(s);
            }
        }
    }

    void saveSections() {
        ArrayList<String[]> rows = new ArrayList<>();
        for (Section s : sections) {
            rows.add(new String[]{
                    s.sectionId,
                    s.name,
                    s.squadronId,
                    encodeDuties(s.duties)
            });
        }
        writeCsv(SECTS, rows);
    }

    // --------------------------
    // Load/Save: Employees
    // --------------------------

    void loadEmployees() {
        employees.clear();
        for (String[] r : readCsv(EMPS)) {
            // employeeId, rank, first, last, type, skill, team, rater, sectionIds, dutyAssign
            if (r.length >= 6) {
                Employee e = new Employee(r[0].trim());
                e.rank = safeGet(r, 1);
                e.firstName = safeGet(r, 2);
                e.lastName = safeGet(r, 3);
                e.type = EmploymentType.safeParse(safeGet(r, 4));

                try { e.skillLevel = Integer.parseInt(safeGet(r, 5)); }
                catch (Exception ex) { e.skillLevel = 0; }

                if (r.length >= 7) e.teamName = safeGet(r, 6);
                if (r.length >= 8) e.raterEmployeeId = safeGet(r, 7);
                if (r.length >= 9) e.sectionIds = splitPipe(safeGet(r, 8));
                if (r.length >= 10) e.dutyAssignments = decodeDutyAssign(safeGet(r, 9));

                employees.add(e);
            }
        }
    }

    void saveEmployees() {
        ArrayList<String[]> rows = new ArrayList<>();
        for (Employee e : employees) {
            rows.add(new String[]{
                    e.employeeId,
                    e.rank,
                    e.firstName,
                    e.lastName,
                    e.type.toString(),
                    String.valueOf(e.skillLevel),
                    e.teamName,
                    e.raterEmployeeId,
                    joinPipe(e.sectionIds),
                    encodeDutyAssign(e.dutyAssignments)
            });
        }
        writeCsv(EMPS, rows);
    }

    static String safeGet(String[] r, int idx) {
        if (idx < 0 || idx >= r.length) return "";
        return r[idx].trim();
    }

    static String encodeDutyAssign(List<DutyAssign> list) {
        if (list == null || list.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            DutyAssign a = list.get(i);
            sb.append(cleanCsv(a.sectionId)).append(":").append(cleanCsv(a.dutyName));
            if (i < list.size() - 1) sb.append("|");
        }
        return sb.toString();
    }

    static ArrayList<DutyAssign> decodeDutyAssign(String s) {
        ArrayList<DutyAssign> out = new ArrayList<>();
        if (s == null) return out;
        String t = s.trim();
        if (t.isEmpty()) return out;

        for (String item : t.split("\\|", -1)) {
            String x = item.trim();
            if (x.isEmpty()) continue;

            String[] kv = x.split(":", -1);
            if (kv.length >= 2) {
                String secId = kv[0].trim();
                String duty = kv[1].trim();
                if (!secId.isEmpty() && !duty.isEmpty()) out.add(new DutyAssign(secId, duty));
            }
        }
        return out;
    }

    // --------------------------
    // Load/Save: Shifts
    // --------------------------

    void loadShifts() {
        shifts.clear();
        // shiftId,name,start,end,patternType,weekStart,weekEnd,rotLen,workBlock,teams,anchorDate
        for (String[] r : readCsv(SHIFTS)) {
            if (r.length >= 4) {
                String id = safeGet(r, 0);
                String name = safeGet(r, 1);
                LocalTime start = Input.parseTimeFlexible(safeGet(r, 2));
                LocalTime end = Input.parseTimeFlexible(safeGet(r, 3));
                if (start == null) start = LocalTime.of(7, 0);
                if (end == null) end = LocalTime.of(17, 0);

                ShiftTemplate sh = new ShiftTemplate(id, name, start, end);

                if (r.length >= 5) {
                    try { sh.patternType = ShiftPatternType.valueOf(safeGet(r, 4)); }
                    catch (Exception ignored) {}
                }
                if (r.length >= 7) {
                    DayOfWeek ws = Input.parseDayOfWeek(safeGet(r, 5));
                    DayOfWeek we = Input.parseDayOfWeek(safeGet(r, 6));
                    if (ws != null) sh.weekStart = ws;
                    if (we != null) sh.weekEnd = we;
                }
                if (r.length >= 11) {
                    try { sh.rotationLengthDays = Integer.parseInt(safeGet(r, 7)); } catch (Exception ignored) {}
                    try { sh.workBlockDays = Integer.parseInt(safeGet(r, 8)); } catch (Exception ignored) {}
                    sh.rotationTeams = splitPipe(safeGet(r, 9));
                    LocalDate ad = Input.parseDateFlexible(safeGet(r, 10));
                    if (ad != null) sh.rotationAnchorDate = ad;
                }

                if (sh.rotationTeams.isEmpty()) sh.rotationTeams = new ArrayList<>(Arrays.asList("RED","WHITE","BLUE"));

                shifts.add(sh);
            }
        }
    }

    void saveShifts() {
        ArrayList<String[]> rows = new ArrayList<>();
        for (ShiftTemplate sh : shifts) {
            rows.add(new String[]{
                    sh.shiftId,
                    sh.name,
                    sh.startTime.toString(),
                    sh.endTime.toString(),
                    sh.patternType.toString(),
                    sh.weekStart.toString(),
                    sh.weekEnd.toString(),
                    String.valueOf(sh.rotationLengthDays),
                    String.valueOf(sh.workBlockDays),
                    encodeShiftTeams(sh.rotationTeams),
                    sh.rotationAnchorDate.toString()
            });
        }
        writeCsv(SHIFTS, rows);
    }

    // --------------------------
    // Load/Save: Events
    // --------------------------

    void loadEvents() {
        events.clear();
        // eventId,employeeId,type,start,end,title
        for (String[] r : readCsv(EVENTS)) {
            if (r.length >= 6) {
                String id = safeGet(r, 0);
                String emp = safeGet(r, 1);
                EventType type;
                try { type = EventType.valueOf(safeGet(r, 2)); }
                catch (Exception ex) { type = EventType.OTHER; }

                LocalDateTime start = Input.parseDateTimeFlexible(safeGet(r, 3));
                LocalDateTime end = Input.parseDateTimeFlexible(safeGet(r, 4));
                String title = safeGet(r, 5);

                if (start == null || end == null) continue;
                events.add(new CalendarEvent(id, emp, type, start, end, title));
            }
        }
    }

    void saveEvents() {
        ArrayList<String[]> rows = new ArrayList<>();
        for (CalendarEvent ev : events) {
            rows.add(new String[]{
                    ev.eventId,
                    ev.employeeId,
                    ev.type.toString(),
                    ev.start.toString(),
                    ev.end.toString(),
                    ev.title
            });
        }
        writeCsv(EVENTS, rows);
    }
}

// ============================================================
// EMPLOYEE DAILY SUMMARY HOLDER
// ============================================================
class EmployeeDaySummary {
    ArrayList<CalendarEvent> shiftBlocks = new ArrayList<>();
    ArrayList<CalendarEvent> otherEvents = new ArrayList<>();
    AvailabilityStatus availabilityStatus = AvailabilityStatus.NOT_SCHEDULED;
}

// ============================================================
// FEDERAL HOLIDAYS (Observed)
// ============================================================
// Notes:
// - Observed rule: if holiday falls on Sat -> observed Fri; Sun -> observed Mon
// - This list is intentionally limited to common federal holidays.
// ============================================================
class HolidayRules {

    static boolean isFederalHolidayObserved(LocalDate date) {
        int year = date.getYear();
        Set<LocalDate> hols = federalHolidaysObserved(year);
        return hols.contains(date);
    }

    static Set<LocalDate> federalHolidaysObserved(int year) {
        Set<LocalDate> hols = new HashSet<>();

        // Fixed-date holidays (observed adjustment handled below)
        hols.add(observed(LocalDate.of(year, 1, 1)));   // New Year's Day
        hols.add(observed(LocalDate.of(year, 6, 19)));  // Juneteenth
        hols.add(observed(LocalDate.of(year, 7, 4)));   // Independence Day
        hols.add(observed(LocalDate.of(year, 11, 11))); // Veterans Day
        hols.add(observed(LocalDate.of(year, 12, 25))); // Christmas Day

        // Nth weekday holidays
        hols.add(nthWeekdayOfMonth(year, Month.JANUARY, DayOfWeek.MONDAY, 3));   // MLK Day
        hols.add(nthWeekdayOfMonth(year, Month.FEBRUARY, DayOfWeek.MONDAY, 3));  // Presidents Day
        hols.add(lastWeekdayOfMonth(year, Month.MAY, DayOfWeek.MONDAY));         // Memorial Day
        hols.add(nthWeekdayOfMonth(year, Month.SEPTEMBER, DayOfWeek.MONDAY, 1)); // Labor Day
        hols.add(nthWeekdayOfMonth(year, Month.OCTOBER, DayOfWeek.MONDAY, 2));   // Columbus Day
        hols.add(nthWeekdayOfMonth(year, Month.NOVEMBER, DayOfWeek.THURSDAY, 4));// Thanksgiving

        return hols;
    }

    static LocalDate observed(LocalDate actual) {
        DayOfWeek dow = actual.getDayOfWeek();
        if (dow == DayOfWeek.SATURDAY) return actual.minusDays(1);
        if (dow == DayOfWeek.SUNDAY) return actual.plusDays(1);
        return actual;
    }

    static LocalDate nthWeekdayOfMonth(int year, Month month, DayOfWeek dow, int n) {
        LocalDate d = LocalDate.of(year, month, 1);
        int count = 0;
        while (d.getMonth() == month) {
            if (d.getDayOfWeek() == dow) {
                count++;
                if (count == n) return d;
            }
            d = d.plusDays(1);
        }
        return LocalDate.of(year, month, 1);
    }

    static LocalDate lastWeekdayOfMonth(int year, Month month, DayOfWeek dow) {
        LocalDate d = LocalDate.of(year, month, month.length(Year.isLeap(year)));
        while (d.getMonth() == month) {
            if (d.getDayOfWeek() == dow) return d;
            d = d.minusDays(1);
        }
        return LocalDate.of(year, month, 1);
    }
}
