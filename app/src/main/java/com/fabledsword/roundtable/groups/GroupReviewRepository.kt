package com.fabledsword.roundtable.groups

import com.fabledsword.roundtable.api.GroupReviewApi
import com.fabledsword.roundtable.models.wire.Group
import com.fabledsword.roundtable.models.wire.GroupReview
import com.fabledsword.roundtable.models.wire.PendingGroup
import com.fabledsword.roundtable.models.wire.SimilarGroup
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/** Deciding on proposed spaces — and helping people not propose a duplicate in
 *  the first place.
 *
 *  Separate from [GroupsRepository] for the same reason [GroupOffersRepository]
 *  is: browsing spaces, negotiating entry to one, and ruling on whether one
 *  should exist are three different jobs.
 */
@Singleton
class GroupReviewRepository @Inject constructor(
    retrofit: Retrofit,
) {
    private val api: GroupReviewApi = retrofit.create()

    /** Groups that may already cover [name] + [description]. Empty for a name
     *  under 2 characters — the server declines to guess from one letter. */
    suspend fun similar(name: String, description: String?): List<SimilarGroup> =
        api.similar(name, description?.ifBlank { null }).items

    /** Proposals awaiting review, each with its lookalikes. Requires the
     *  approve_groups capability; 403 otherwise. */
    suspend fun pending(): List<PendingGroup> = api.pending().items

    /** Approve or reject a proposal. [reason] is REQUIRED when rejecting — the
     *  server refuses a reasonless rejection, and the reason is shown to the
     *  person who proposed it. */
    suspend fun review(id: String, approve: Boolean, reason: String? = null): Group =
        api.review(id, GroupReview(approve = approve, reason = reason))
}
