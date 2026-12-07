package com.carsharing.support.application.service;

import com.carsharing.shared.security.AuthenticatedUser;
import com.carsharing.support.application.dto.CaseMessagePageResponse;
import com.carsharing.support.application.dto.CaseMessageResponse;
import com.carsharing.support.application.dto.CaseResponse;
import com.carsharing.support.application.dto.MarkReadRequest;
import com.carsharing.support.application.dto.OpenCaseRequest;
import com.carsharing.support.application.dto.PostMessageRequest;
import com.carsharing.support.application.dto.RateRequest;
import com.carsharing.support.application.dto.UnreadResponse;
import java.util.List;
import java.util.UUID;

/** A renter's or host's support requests: open one, talk to support in its thread, say it is solved, rate it. */
public interface ISupportCaseService {

    List<CaseResponse> mine(AuthenticatedUser user);

    CaseResponse open(AuthenticatedUser user, OpenCaseRequest request);

    CaseResponse get(AuthenticatedUser user, UUID caseId);

    /** The public thread, oldest to newest; no {@code before}: the latest page. */
    CaseMessagePageResponse messages(AuthenticatedUser user, UUID caseId, Long before, Integer limit);

    CaseMessageResponse write(AuthenticatedUser user, UUID caseId, PostMessageRequest request);

    CaseResponse markRead(AuthenticatedUser user, UUID caseId, MarkReadRequest request);

    CaseResponse solve(AuthenticatedUser user, UUID caseId);

    CaseResponse rate(AuthenticatedUser user, UUID caseId, RateRequest request);

    UnreadResponse unread(AuthenticatedUser user);
}
