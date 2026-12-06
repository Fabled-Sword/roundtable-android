package com.fabledsword.roundtable.account

import com.fabledsword.roundtable.api.OidcApi
import com.fabledsword.roundtable.api.SessionsApi
import com.fabledsword.roundtable.api.UsersApi
import com.fabledsword.roundtable.models.wire.DeviceSession
import com.fabledsword.roundtable.models.wire.HandleRequest
import com.fabledsword.roundtable.models.wire.HandleRequestInput
import com.fabledsword.roundtable.models.wire.OidcLinks
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/** Signed-in account management beyond editable profile fields: the handle-change
 *  request workflow, linked OIDC identities and signed-in devices. All ride the app
 *  session cookie. */
@Singleton
class AccountRepository @Inject constructor(retrofit: Retrofit) {
    private val users: UsersApi = retrofit.create()
    private val oidc: OidcApi = retrofit.create()
    private val sessions: SessionsApi = retrofit.create()

    /** The caller's pending handle-change request, or null if none is open. */
    suspend fun pendingHandleRequest(): HandleRequest? = users.handleRequest().request

    suspend fun requestHandle(handle: String, note: String?): HandleRequest =
        users.requestHandle(HandleRequestInput(handle = handle, note = note))

    suspend fun cancelHandleRequest() = users.cancelHandleRequest()

    suspend fun oidcLinks(): OidcLinks = oidc.links()

    suspend fun unlinkOidc(slug: String) = oidc.unlink(slug)

    suspend fun deviceSessions(): List<DeviceSession> = sessions.list().sessions

    suspend fun endSession(id: String) = sessions.end(id)

    suspend fun endOtherSessions() = sessions.endOthers()
}
