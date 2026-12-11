package com.smartparking.exception;

public class SlotUnavailableException extends ParkingException {

    private static final long serialVersionUID = 1L;

    public SlotUnavailableException(String message) {
        super(message);
    }
}
