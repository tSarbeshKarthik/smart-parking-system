package com.smartparking.util;

import com.smartparking.model.ParkingTransaction;

import java.time.format.DateTimeFormatter;

/** Thread-safe console output helpers. */
public final class ConsolePrinter {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private ConsolePrinter() { }

    public static synchronized void println(String text) {
        System.out.println(text);
    }

    public static void banner(String title) {
        String line = "=".repeat(70);
        println("\n" + line + "\n  " + title + "\n" + line);
    }

    public static String receipt(ParkingTransaction t) {
        StringBuilder sb = new StringBuilder();
        sb.append("  +--------------------------------------------+\n");
        sb.append(String.format("  | PARKING RECEIPT  %-26s|%n", t.getTransactionId()));
        sb.append("  +--------------------------------------------+\n");
        sb.append(String.format("  | Vehicle : %-33s|%n", t.getVehicle().getNumber() + " (" + t.getVehicle().getType().getLabel() + ")"));
        sb.append(String.format("  | Owner   : %-33s|%n", t.getVehicle().getOwnerName()));
        sb.append(String.format("  | Slot    : %-33s|%n", t.getSlot().getSlotId()));
        sb.append(String.format("  | Entry   : %-33s|%n", t.getEntryTime().format(TIME)));
        sb.append(String.format("  | Exit    : %-33s|%n", t.getExitTime().format(TIME)));
        sb.append(String.format("  | Minutes : %-33d|%n", t.getDurationMinutes()));
        sb.append(String.format("  | Charge  : Rs.%-30.2f|%n", t.getCharge()));
        sb.append("  +--------------------------------------------+");
        return sb.toString();
    }
}
