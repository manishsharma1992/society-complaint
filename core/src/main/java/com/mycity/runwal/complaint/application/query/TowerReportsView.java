package com.mycity.runwal.complaint.application.query;

/** A tower's reports for one month, as PDF files. */
public record TowerReportsView(String tower, byte[] staffReport, byte[] attendance) {
}
