package com.smartparking.util;

import com.smartparking.model.ParkingTransaction;
import com.smartparking.model.Reservation;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Persists transactions (.txt) and reservations (.csv) with buffered character streams (Unit III). */
public class FileLogger {

    private static final String RESERVATION_HEADER = "reservationId,userId,vehicle,slot,action,timestamp";

    private final File transactionFile;
    private final File reservationFile;

    public FileLogger(String directory) {
        File dir = new File(directory);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IllegalStateException("Cannot create data directory: " + directory);
        }
        this.transactionFile = new File(dir, "transactions.txt");
        this.reservationFile = new File(dir, "reservations.csv");
    }

    public synchronized void logTransaction(ParkingTransaction txn) throws IOException {
        try (BufferedWriter out = new BufferedWriter(new FileWriter(transactionFile, true))) {
            out.write(txn.toRecord());
            out.newLine();
        }
    }

    public synchronized void logReservation(Reservation reservation, String action) throws IOException {
        boolean newFile = !reservationFile.exists() || reservationFile.length() == 0;
        try (BufferedWriter out = new BufferedWriter(new FileWriter(reservationFile, true))) {
            if (newFile) {
                out.write(RESERVATION_HEADER);
                out.newLine();
            }
            out.write(reservation.toCsv(action));
            out.newLine();
        }
    }

    public synchronized List<String> readTransactions() throws IOException {
        return readLines(transactionFile);
    }

    /** Reservation log lines without the header row. */
    public synchronized List<String> readReservations() throws IOException {
        List<String> lines = readLines(reservationFile);
        if (!lines.isEmpty() && lines.get(0).equals(RESERVATION_HEADER)) {
            lines.remove(0);
        }
        return lines;
    }

    /** Deletes old log files so a fresh run starts clean. */
    public synchronized void reset() {
        transactionFile.delete();
        reservationFile.delete();
    }

    private List<String> readLines(File file) throws IOException {
        List<String> lines = new ArrayList<>();
        if (!file.exists()) {
            return lines;
        }
        try (BufferedReader in = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = in.readLine()) != null) {
                lines.add(line);
            }
        }
        return lines;
    }
}
