package com.mohamedbenzraidi.proconnect.connection.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public class SendConnectionRequest {
    @NotNull
    private UUID receiverId;

    public SendConnectionRequest() {}

    public SendConnectionRequest(UUID receiverId) {
        this.receiverId = receiverId;
    }

    public UUID getReceiverId() { return receiverId; }
    public void setReceiverId(UUID receiverId) { this.receiverId = receiverId; }
}