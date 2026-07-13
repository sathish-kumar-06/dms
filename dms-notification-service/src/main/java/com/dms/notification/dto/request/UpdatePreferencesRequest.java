package com.dms.notification.dto.request;

import lombok.Data;

@Data
public class UpdatePreferencesRequest {
    private Boolean smsEnabled;
    private Boolean emailEnabled;
    private Boolean pushEnabled;
    private Boolean orderUpdates;
    private Boolean etaUpdates;
    private Boolean driverUpdates;
    private String  phone;
    private String  email;
    private String  fcmToken;
    private String  language;
}
