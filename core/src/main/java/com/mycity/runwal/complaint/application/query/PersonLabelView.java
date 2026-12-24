package com.mycity.runwal.complaint.application.query;

/**
 * @param trade PLUMBER, ELECTRICIAN, ... or null
 * @param admin of the society or of a tower
 */
public record PersonLabelView(String name, String trade, boolean admin) {
}
