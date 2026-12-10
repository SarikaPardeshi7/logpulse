package com.logpulse.alert.service;

import com.logpulse.alert.model.AlertRecord;

public interface Notifier {

    void send(AlertRecord alert);
}