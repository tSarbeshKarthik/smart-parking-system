package com.smartparking.exception;

public class InvalidVehicleDetailsException extends ParkingException {

    private static final long serialVersionUID = 1L;

    public InvalidVehicleDetailsException(String message) {
        super(message);
    }
}
