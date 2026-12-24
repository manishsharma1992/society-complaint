package com.mycity.runwal.complaint.domain.model.report;

import com.mycity.runwal.complaint.domain.exception.InvalidComplaintException;
import com.mycity.runwal.shared.ddd.annotation.ValueObject;
import java.util.regex.Pattern;

/** One plain address, e.g. a tower committee's mailbox. */
@ValueObject
public record EmailAddress(String value) {

    private static final int MAX_LENGTH = 254;
    private static final Pattern ONE_ADDRESS =
            Pattern.compile("[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)+");

    public EmailAddress {
        value = value == null ? "" : value.strip();
        if (value.length() > MAX_LENGTH || !ONE_ADDRESS.matcher(value).matches()) {
            throw new InvalidComplaintException("That is not an email address");
        }
    }
}
