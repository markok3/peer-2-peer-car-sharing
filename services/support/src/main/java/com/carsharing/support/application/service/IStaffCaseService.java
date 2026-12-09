package com.carsharing.support.application.service;

import com.carsharing.shared.security.AuthenticatedUser;
import com.carsharing.support.application.dto.AssignRequest;
import com.carsharing.support.application.dto.PostMessageRequest;
import com.carsharing.support.application.dto.PriorityRequest;
import com.carsharing.support.application.dto.StaffCaseResponse;
import com.carsharing.support.application.dto.StaffCaseSummaryResponse;
import com.carsharing.support.application.dto.StaffEntryPageResponse;
import com.carsharing.support.application.dto.StaffEntryResponse;
import com.carsharing.support.application.dto.StaffOpenCaseRequest;
import com.carsharing.support.application.dto.StaffReplyRequest;
import com.carsharing.support.application.dto.StatusRequest;
import com.carsharing.support.application.dto.SupportStatsResponse;
import com.carsharing.support.application.enums.CaseQueue;
import com.carsharing.support.domain.enums.RequesterKind;
import java.util.List;
import java.util.UUID;

/** Staff work cases in the console: queues, the thread with notes, replies, assignment, priority and status. */
public interface IStaffCaseService {

    /** A queue, or every case of one requester when {@code requesterKind} and {@code requesterId} are given. */
    List<StaffCaseSummaryResponse> queue(AuthenticatedUser agent, CaseQueue queue, RequesterKind requesterKind,
                                         UUID requesterId, UUID listingId, UUID bookingId, UUID claimId);

    StaffCaseResponse open(AuthenticatedUser agent, StaffOpenCaseRequest request);

    StaffCaseResponse get(UUID caseId);

    StaffEntryPageResponse entries(UUID caseId, Long before, Integer limit);

    StaffEntryResponse reply(AuthenticatedUser agent, UUID caseId, StaffReplyRequest request);

    StaffEntryResponse note(AuthenticatedUser agent, UUID caseId, PostMessageRequest request);

    StaffCaseResponse assign(UUID caseId, AssignRequest request);

    StaffCaseResponse reprioritize(UUID caseId, PriorityRequest request);

    StaffCaseResponse setStatus(AuthenticatedUser agent, UUID caseId, StatusRequest request);

    SupportStatsResponse stats(AuthenticatedUser agent);
}
