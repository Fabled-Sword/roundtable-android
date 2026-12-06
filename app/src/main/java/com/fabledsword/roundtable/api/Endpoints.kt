package com.fabledsword.roundtable.api

import com.fabledsword.roundtable.models.wire.Achievements
import com.fabledsword.roundtable.models.wire.AppealPage
import com.fabledsword.roundtable.models.wire.AppealRequest
import com.fabledsword.roundtable.models.wire.AppealResult
import com.fabledsword.roundtable.models.wire.Author
import com.fabledsword.roundtable.models.wire.ConversationAlertsPage
import com.fabledsword.roundtable.models.wire.AnnouncementPage
import com.fabledsword.roundtable.models.wire.ChannelName
import com.fabledsword.roundtable.models.wire.ChannelOrderBody
import com.fabledsword.roundtable.models.wire.NewOwner
import com.fabledsword.roundtable.models.wire.ClientVersion
import com.fabledsword.roundtable.models.wire.CustomEmoji
import com.fabledsword.roundtable.models.wire.DeviceSessions
import com.fabledsword.roundtable.models.wire.ContentHistory
import com.fabledsword.roundtable.models.wire.ChatMessage
import com.fabledsword.roundtable.models.wire.ChatRoom
import com.fabledsword.roundtable.models.wire.CreateRoomRequest
import com.fabledsword.roundtable.models.wire.CreateEventInput
import com.fabledsword.roundtable.models.wire.DisplayBadges
import com.fabledsword.roundtable.models.wire.RolesBadges
import com.fabledsword.roundtable.models.wire.RoomPinRequest
import com.fabledsword.roundtable.models.wire.EditMessageRequest
import com.fabledsword.roundtable.models.wire.EmojiRegistry
import com.fabledsword.roundtable.models.wire.EventDetail
import com.fabledsword.roundtable.models.wire.EventPage
import com.fabledsword.roundtable.models.wire.EventSummary
import com.fabledsword.roundtable.models.wire.EventUpdate
import com.fabledsword.roundtable.models.wire.BlockedPage
import com.fabledsword.roundtable.models.wire.BurstPage
import com.fabledsword.roundtable.models.wire.FeedPage
import com.fabledsword.roundtable.models.wire.RepliesPage
import com.fabledsword.roundtable.models.wire.HighlightPage
import com.fabledsword.roundtable.models.wire.Group
import com.fabledsword.roundtable.models.wire.GroupAnswer
import com.fabledsword.roundtable.models.wire.GroupChannel
import com.fabledsword.roundtable.models.wire.GroupCreate
import com.fabledsword.roundtable.models.wire.GroupInvitationPage
import com.fabledsword.roundtable.models.wire.GroupInviteRequest
import com.fabledsword.roundtable.models.wire.GroupJoinAsk
import com.fabledsword.roundtable.models.wire.GroupJoinRequestPage
import com.fabledsword.roundtable.models.wire.GroupPage
import com.fabledsword.roundtable.models.wire.HandleRejection
import com.fabledsword.roundtable.models.wire.HandleRequestPage
import com.fabledsword.roundtable.models.wire.GroupReview
import com.fabledsword.roundtable.models.wire.PendingGroups
import com.fabledsword.roundtable.models.wire.SharedRoomsPage
import com.fabledsword.roundtable.models.wire.SimilarGroups
import com.fabledsword.roundtable.models.wire.GroupStatusAck
import com.fabledsword.roundtable.models.wire.GroupUpdate
import com.fabledsword.roundtable.models.wire.HandleRequest
import com.fabledsword.roundtable.models.wire.HandleRequestEnvelope
import com.fabledsword.roundtable.models.wire.HandleRequestInput
import com.fabledsword.roundtable.models.wire.OidcLinks
import com.fabledsword.roundtable.models.wire.CreateInvite
import com.fabledsword.roundtable.models.wire.Invite
import com.fabledsword.roundtable.models.wire.InviteInfo
import com.fabledsword.roundtable.models.wire.InvitesPage
import com.fabledsword.roundtable.models.wire.MembershipUpdate
import com.fabledsword.roundtable.models.wire.NotifyLevelRequest
import com.fabledsword.roundtable.models.wire.LoginRequest
import com.fabledsword.roundtable.models.wire.MarkAllReadResponse
import com.fabledsword.roundtable.models.wire.MarkReadRequest
import com.fabledsword.roundtable.models.wire.MediaAsset
import com.fabledsword.roundtable.models.wire.MentionSearchPage
import com.fabledsword.roundtable.models.wire.MessageList
import com.fabledsword.roundtable.models.wire.MessagesPage
import com.fabledsword.roundtable.models.wire.RoomsPage
import com.fabledsword.roundtable.models.wire.NativeExchangeRequest
import com.fabledsword.roundtable.models.wire.PasswordResetRequest
import com.fabledsword.roundtable.models.wire.NotificationPage
import com.fabledsword.roundtable.models.wire.UnreadCount
import com.fabledsword.roundtable.models.wire.AddPersonRequest
import com.fabledsword.roundtable.models.wire.Photo
import com.fabledsword.roundtable.models.wire.PhotoCandidates
import com.fabledsword.roundtable.models.wire.PhotoPage
import com.fabledsword.roundtable.models.wire.PhotoPeoplePage
import com.fabledsword.roundtable.models.wire.PhotoPerson
import com.fabledsword.roundtable.models.wire.PollPromoteRequest
import com.fabledsword.roundtable.models.wire.PollPromoted
import com.fabledsword.roundtable.models.wire.PollSummary
import com.fabledsword.roundtable.models.wire.PollVoteRequest
import com.fabledsword.roundtable.models.wire.Post
import com.fabledsword.roundtable.models.wire.RoomPhotoPage
import com.fabledsword.roundtable.models.wire.VisibilityRequest
import com.fabledsword.roundtable.models.wire.CreatePromotionRequest
import com.fabledsword.roundtable.models.wire.PromotionSuggestion
import com.fabledsword.roundtable.models.wire.RetitlePromotionRequest
import com.fabledsword.roundtable.models.wire.NotificationPrefs
import com.fabledsword.roundtable.models.wire.ProfileUpdate
import com.fabledsword.roundtable.models.wire.PinsRequest
import com.fabledsword.roundtable.models.wire.PinMessageRequest
import com.fabledsword.roundtable.models.wire.PinsResult
import com.fabledsword.roundtable.models.wire.PublicConfig
import com.fabledsword.roundtable.models.wire.ReactionRequest
import com.fabledsword.roundtable.models.wire.ReceiptsResponse
import com.fabledsword.roundtable.models.wire.ReorderPinsRequest
import com.fabledsword.roundtable.models.wire.GoldStarHand
import com.fabledsword.roundtable.models.wire.ReactionResult
import com.fabledsword.roundtable.models.wire.Reactors
import com.fabledsword.roundtable.models.wire.RegisterRequest
import com.fabledsword.roundtable.models.wire.RegisterResult
import com.fabledsword.roundtable.models.wire.MyReport
import com.fabledsword.roundtable.models.wire.ModerationState
import com.fabledsword.roundtable.models.wire.ReportPage
import com.fabledsword.roundtable.models.wire.ReportRequest
import com.fabledsword.roundtable.models.wire.ReportStatusUpdate
import com.fabledsword.roundtable.models.wire.SuspendRequest
import com.fabledsword.roundtable.models.wire.TagSuggestionPage
import com.fabledsword.roundtable.models.wire.RsvpRequest
import com.fabledsword.roundtable.models.wire.RulesAck
import com.fabledsword.roundtable.models.wire.RulesPage
import com.fabledsword.roundtable.models.wire.Welcome
import com.fabledsword.roundtable.models.wire.WelcomeAck
import com.fabledsword.roundtable.models.wire.EventSearchPage
import com.fabledsword.roundtable.models.wire.GroupSearchPage
import com.fabledsword.roundtable.models.wire.MessageSearchPage
import com.fabledsword.roundtable.models.wire.PeopleSearchPage
import com.fabledsword.roundtable.models.wire.PostSearchPage
import com.fabledsword.roundtable.models.wire.SearchResults
import com.fabledsword.roundtable.models.wire.SendMessageRequest
import com.fabledsword.roundtable.models.wire.SelfUser
import com.fabledsword.roundtable.models.wire.AddClipRequest
import com.fabledsword.roundtable.models.wire.PlayClipRequest
import com.fabledsword.roundtable.models.wire.SkipRequest
import com.fabledsword.roundtable.models.wire.SoundClip
import com.fabledsword.roundtable.models.wire.SoundboardPage
import com.fabledsword.roundtable.models.wire.TurnCredentials
import com.fabledsword.roundtable.models.wire.UserSearchPage
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

interface AuthApi {
    @POST("api/auth/login")
    suspend fun login(
        @Body body: LoginRequest,
    ): SelfUser

    // Create an account (optionally via an invite). Does NOT return a session —
    // the caller signs in afterwards (or verifies email first).
    @POST("api/auth/register")
    suspend fun register(
        @Body body: RegisterRequest,
    ): RegisterResult

    @POST("api/auth/logout")
    suspend fun logout()

    // Swaps the native SSO one-time code (from the roundtable://auth redirect) for
    // a session. The Set-Cookie on the 200 is captured by AuthCookieInterceptor.
    @POST("api/auth/oidc/native/exchange")
    suspend fun nativeExchange(
        @Body body: NativeExchangeRequest,
    ): SelfUser

    // Filed from the session the member already holds — a suspension confines a
    // login rather than refusing it. No password, because an SSO-only member
    // has none and must be able to appeal too.
    @POST("api/appeal")
    suspend fun appeal(
        @Body body: AppealRequest,
    ): AppealResult

    // Ask for a reset link by email. Answers 200 whether or not that address has
    // an account here — deliberately, so the endpoint cannot be used to ask who
    // is a member — which means the CLIENT must not claim anything the server
    // refused to. 429 {"error": "rate_limited", "retry_after": <seconds>} when
    // the per-address or per-IP bucket is spent; every call sends mail.
    @POST("api/auth/password-reset/request")
    suspend fun requestPasswordReset(
        @Body body: PasswordResetRequest,
    )

    // Another verification link, for one that expired or never arrived. Same
    // contract as the reset above and for the same reason: 200 whether or not
    // that address has an unverified account, 429 with retry_after when metered.
    @POST("api/auth/verify-email/resend")
    suspend fun resendVerification(
        @Body body: PasswordResetRequest,
    )
}

interface ConfigApi {
    @GET("api/config")
    suspend fun config(): PublicConfig
}

interface VoiceApi {
    // Ephemeral TURN relay credentials, minted per call join. A 204 (empty body)
    // means STUN-only — voice disabled or no relay configured — so the return is
    // Response<…> and the repository maps a null/absent body to "no TURN".
    @GET("api/voice/turn-credentials")
    suspend fun turnCredentials(): Response<TurnCredentials>
}

/** Reading ANOTHER member: their public profile, what they have earned, where
 *  you overlap, and what the community kept of what they said.
 *
 *  Split from [UsersApi] when that interface crossed detekt's eleven-function
 *  ceiling — but the line was already drawn, and drawn in the app: every one of
 *  these is used by MemberRepository and none of the rest is. UsersApi is now
 *  what it always meant: YOUR OWN account.
 */
interface MembersApi {
    // Public profile of another member by handle.
    @GET("api/users/by-handle/{handle}")
    suspend fun byHandle(
        @Path("handle") handle: String,
    ): Author

    // Match users by display name or handle (feeds the group member-add picker).
    @GET("api/users/search")
    suspend fun searchUsers(
        @Query("q") q: String,
    ): UserSearchPage

    // A member's achievements: level, streaks, progress, earned badges, pins.
    @GET("api/users/{id}/achievements")
    suspend fun achievements(
        @Path("id") id: String,
    ): Achievements

    // The channels the caller and this member are both in. The intersection is
    // computed server-side from BOTH membership sets, so the list can never
    // carry a room the caller is not in.
    @GET("api/users/{id}/shared-rooms")
    suspend fun sharedRooms(
        @Path("id") id: String,
    ): SharedRoomsPage

    // What the community kept of what this member said: promotions whose
    // stretch of conversation contains something they wrote. Filtered by the
    // same visibility the stream uses, so a promotion of a private space's
    // channel never reaches somebody outside it.
    @GET("api/users/{id}/lifted")
    suspend fun lifted(
        @Path("id") id: String,
    ): FeedPage
}

interface UsersApi {
    // Authoritative self view incl. effective capabilities (drives gated UI).
    // The login/exchange responses omit capabilities, so hydrate from here.
    @GET("api/users/me")
    suspend fun me(): SelfUser

    // Edit own profile; returns the updated self view.
    @PATCH("api/users/me")
    suspend fun updateMe(
        @Body body: ProfileUpdate,
    ): SelfUser

    // The notification preferences, saved on change rather than behind the
    // profile's Save button. Same route — the server updates only the keys it
    // is given, so this leaves the name and bio untouched.
    @PATCH("api/users/me")
    suspend fun updatePrefs(
        @Body body: NotificationPrefs,
    ): SelfUser

    // Upload a new avatar (multipart "file"); returns the updated self view.
    @Multipart
    @POST("api/users/me/avatar")
    suspend fun uploadAvatar(
        @Part part: MultipartBody.Part,
    ): SelfUser

    // The caller's pending handle-change request, wrapped as {request: … | null}.
    @GET("api/users/me/handle-request")
    suspend fun handleRequest(): HandleRequestEnvelope

    // Request a new handle (or edit the open request) — awaits admin approval.
    @POST("api/users/me/handle-request")
    suspend fun requestHandle(
        @Body body: HandleRequestInput,
    ): HandleRequest

    // Cancel the caller's pending handle-change request.
    @DELETE("api/users/me/handle-request")
    suspend fun cancelHandleRequest()
}

// Signed-in devices. Ending a session other than this one leaves
// this app signed in; ending this one is signing out, which the app does through
// AuthApi.logout instead, so it is not offered here.
interface SessionsApi {
    @GET("api/auth/sessions")
    suspend fun list(): DeviceSessions

    @DELETE("api/auth/sessions/{id}")
    suspend fun end(
        @Path("id") id: String,
    )

    @POST("api/auth/sessions/end-others")
    suspend fun endOthers()
}

interface OidcApi {
    // External identities linked to the signed-in account, plus has_password
    // (which gates unlinking the last remaining login method).
    @GET("api/auth/oidc/links")
    suspend fun links(): OidcLinks

    // Unlink an external identity by its provider slug.
    @DELETE("api/auth/oidc/links/{slug}")
    suspend fun unlink(
        @Path("slug") slug: String,
    )

    // Redeem a native link_code (from the roundtable://auth?link_code= handoff):
    // PKCE-proves the app started the flow, and the server attaches the external
    // identity to THIS authenticated session's user. Body reuses {code, verifier}.
    @POST("api/auth/oidc/native/link-exchange")
    suspend fun linkExchange(
        @Body body: NativeExchangeRequest,
    )
}

interface InviteApi {
    // Unauthenticated: validate a token from an invite link + prefill a bound email.
    @GET("api/invites/validate")
    suspend fun validate(
        @Query("token") token: String,
    ): InviteInfo

    // The viewer's invites (admins also see others'), newest first.
    @GET("api/invites")
    suspend fun list(): InvitesPage

    // Create an invite link; returns the new invite (incl. its shareable url).
    @POST("api/invites")
    suspend fun create(
        @Body body: CreateInvite,
    ): Invite

    // Revoke an invite (own, or anyone's for admins); returns the updated invite.
    @DELETE("api/invites/{id}")
    suspend fun revoke(
        @Path("id") id: String,
    ): Invite
}

interface MentionsApi {
    // People AND mentionable roles, roles first. Separate from users/search,
    // which also feeds the group member-add picker — a role in those results
    // would be a bug rather than a feature.
    @GET("api/mentions/search")
    suspend fun search(
        @Query("q") q: String,
    ): MentionSearchPage
}

interface BlocksApi {
    // The viewer's own block list, newest first. Private to its owner — there is
    // no admin view of it, and the blocked member is never told.
    @GET("api/blocks")
    suspend fun list(): BlockedPage

    @PUT("api/blocks/{id}")
    suspend fun block(
        @Path("id") id: String,
    )

    @DELETE("api/blocks/{id}")
    suspend fun unblock(
        @Path("id") id: String,
    )
}

interface UpdateApi {
    // Login-gated. 404 = no update channel (dev / pre-release).
    @GET("api/client/version")
    suspend fun version(): ClientVersion

    // Streamed so the (large) APK isn't buffered into memory.
    @Streaming
    @GET("api/client/apk")
    suspend fun downloadApk(): ResponseBody
}

interface FeedApi {
    // Keyset-paginated main feed. Null query params are omitted by Retrofit.
    @GET("api/posts")
    suspend fun feed(
        @Query("cursor") cursor: String?,
        @Query("group") group: String?,
        // The stream's two label axes: PURPOSE and ORIGIN.
        @Query("tag") tag: String?,
        @Query("room") room: String?,
    ): FeedPage
}

/** The only way into the stream: naming a stretch of a room's conversation.
 *
 *  Both endpoints are gated by room membership, so a non-member gets 403 rather
 *  than a promotion of a room they can't read.
 */
interface PromotionsApi {
    // The session around a message, so the sheet opens with a range rather than
    // a blank one. The message is a pivot INTO its session, not its first line.
    @GET("api/promotions/suggest")
    suspend fun suggest(
        @Query("room") roomId: String,
        @Query("message") messageId: String,
    ): PromotionSuggestion

    // Promote it; returns the serialized Post, promotion block and all.
    @POST("api/promotions")
    suspend fun create(
        @Body body: CreatePromotionRequest,
    ): Post

    // Fix the title of your own promotion — the only editable thing it has.
    @PATCH("api/promotions/{id}")
    suspend fun retitle(
        @Path("id") id: String,
        @Body body: RetitlePromotionRequest,
    ): Post
}

// Read-only by design. Nothing authors a post: a post IS a promoted chat
// message, so it is created through PromotionsApi and its one editable part
// (the title) is amended there too.
interface PostsApi {
    // Single post by id (permalink / detail).
    @GET("api/posts/{id}")
    suspend fun get(
        @Path("id") id: String,
    ): Post

    // A post's replies, oldest first, 50 a page.
    @GET("api/posts/{id}/replies")
    suspend fun replies(
        @Path("id") id: String,
        @Query("cursor") cursor: String?,
    ): RepliesPage

    // Soft-delete own post. Taking back your own promotion still works.
    @DELETE("api/posts/{id}")
    suspend fun delete(
        @Path("id") id: String,
    )

    // Undelete. A moderator may restore anything; an author may restore only
    // what they removed themselves, so a moderator's takedown stays down. The
    // path is /api/restore/<type>/<id> — shared with chat messages server-side,
    // but the client only ever restores posts from here.
    @POST("api/restore/post/{id}")
    suspend fun restore(
        @Path("id") id: String,
    )
}

// The custom-emoji registry. Open to any signed-in member: the picker and every
// render of a `:shortcode:` token need it.
// Edit history for any versioned content. `type` is "post" or "message" — one
// endpoint, so one interface rather than a copy per content type.
interface ContentApi {
    @GET("api/history/{type}/{id}")
    suspend fun history(
        @Path("type") targetType: String,
        @Path("id") targetId: String,
    ): ContentHistory
}

interface EmojiApi {
    @GET("api/emoji")
    suspend fun registry(): EmojiRegistry

    // Add one (multipart "file" + shortcode/name fields). Server-gated by the
    // `manage_emoji` capability, which admins hold implicitly.
    @Multipart
    @POST("api/emoji")
    suspend fun create(
        @Part part: MultipartBody.Part,
        @Part("shortcode") shortcode: RequestBody,
        @Part("name") name: RequestBody?,
    ): CustomEmoji

    @DELETE("api/emoji/{id}")
    suspend fun delete(
        @Path("id") id: String,
    )
}

/**
 * The three moderation queues, and suspension.
 *
 * Its own interface rather than more methods on an admin one, because the three
 * queues are gated DIFFERENTLY server-side and that difference is a fact the
 * client has to respect: reports need `moderate_content`, appeals and
 * suspension need `moderate_users`, and handle requests are admin-only (they go
 * through `_require_admin`, not a capability). A caller holding one of the three
 * is refused the others.
 */
interface ModerationApi {
    @GET("api/admin/reports")
    suspend fun reports(
        @Query("status") status: String,
    ): ReportPage

    @PATCH("api/admin/reports/{id}")
    suspend fun updateReport(
        @Path("id") id: String,
        @Body body: ReportStatusUpdate,
    )

    @GET("api/admin/appeals")
    suspend fun appeals(
        @Query("status") status: String,
    ): AppealPage

    @PATCH("api/admin/appeals/{id}")
    suspend fun resolveAppeal(
        @Path("id") id: String,
    )

    @GET("api/admin/handle-requests")
    suspend fun handleRequests(
        @Query("status") status: String,
    ): HandleRequestPage

    @POST("api/admin/handle-requests/{id}/approve")
    suspend fun approveHandle(
        @Path("id") id: String,
    )

    @POST("api/admin/handle-requests/{id}/reject")
    suspend fun rejectHandle(
        @Path("id") id: String,
        @Body body: HandleRejection,
    )

    @GET("api/admin/users/{id}/moderation")
    suspend fun moderationState(
        @Path("id") id: String,
    ): ModerationState

    @POST("api/admin/users/{id}/suspend")
    suspend fun suspend(
        @Path("id") id: String,
        @Body body: SuspendRequest,
    )

    @POST("api/admin/users/{id}/unsuspend")
    suspend fun unsuspend(
        @Path("id") id: String,
    )
}

/** Tag discovery: what to offer while somebody types a label. */
interface TagsApi {
    // `q` is the typed prefix; empty means the most-used overall.
    @GET("api/tags")
    suspend fun autocomplete(
        @Query("q") query: String,
    ): TagSuggestionPage
}

interface ReportsApi {
    // Flag content for moderators (can't report your own).
    @POST("api/reports")
    suspend fun report(
        @Body body: ReportRequest,
    )

    // Whether the CALLER already has an open report on this target. Scoped
    // server-side to the caller — this cannot answer about anybody else.
    @GET("api/reports/mine")
    suspend fun myReport(
        @Query("target_type") targetType: String,
        @Query("target_id") targetId: String,
    ): MyReport

    // Take back a report you filed. 409 once a moderator has ruled on it.
    @DELETE("api/reports/{id}")
    suspend fun withdraw(
        @Path("id") id: String,
    )
}

interface RolesApi {
    // Role registry + per-user assignments (drives the member role badge).
    @GET("api/roles/badges")
    suspend fun badges(): RolesBadges
}

interface BadgesApi {
    // Displayed badges + each user's ≤3 display-badge ids (badges shown by name).
    @GET("api/badges/display")
    suspend fun display(): DisplayBadges

    // Pin the caller's chosen display badges (≤3); returns the stored set.
    @PATCH("api/badges/pins")
    suspend fun pins(
        @Body body: PinsRequest,
    ): PinsResult
}

interface AnnouncementsApi {
    // What is live for THIS viewer right now. The server decides both halves —
    // the clock, and what this person has already put away — so the ribbon
    // renders what it is given rather than filtering a second time.
    @GET("api/announcements")
    suspend fun live(): AnnouncementPage

    // Idempotent: 200 even for a row that has since been deleted, so a stale id
    // from a list fetched a minute ago is not an error worth showing anybody.
    @POST("api/announcements/{id}/dismiss")
    suspend fun dismiss(
        @Path("id") id: String,
    )
}

interface RulesApi {
    // Ordered community rules + the viewer's ack state (drives the feed banner).
    @GET("api/rules")
    suspend fun list(): RulesPage

    // Acknowledge the current rules version; clears needs_ack.
    @POST("api/rules/ack")
    suspend fun ack(): RulesAck
}

interface WelcomeApi {
    // What this place does with a member's things, plus whether THIS member is
    // behind on it. The copy comes down with the answer rather than living in
    // the app: two clients writing their own would be two sets of claims about
    // what the server does, free to drift.
    @GET("api/welcome")
    suspend fun read(): Welcome

    // Acknowledge the current disclosure version; clears needs_ack. Never moves
    // the stored version backwards server-side, so a stale client cannot un-see
    // a newer disclosure.
    @POST("api/welcome/ack")
    suspend fun ack(): WelcomeAck
}

interface MediaApi {
    // Upload an image (multipart field "file"); returns the processed asset.
    // `source=direct` marks one headed straight for the uploader's profile
    // gallery. Omitting it keeps the composer's behaviour: the photo stays
    // private until the message lands somewhere community-wide.
    @Multipart
    @POST("api/media/upload")
    suspend fun upload(
        @Part part: MultipartBody.Part,
        @Part("source") source: RequestBody?,
        // Which validator the server should run. Absent means image, which is
        // every caller but the soundboard.
        @Part("kind") kind: RequestBody?,
    ): MediaAsset
}

interface PhotosApi {
    // One member's photo stream, newest first. `bucket` is a room id or the
    // reserved word "uploads"; omit for everything.
    @GET("api/users/{id}/photos")
    suspend fun forUser(
        @Path("id") userId: String,
        @Query("bucket") bucket: String?,
        @Query("cursor") cursor: String?,
    ): PhotoPage

    // Everything posted in one channel. Membership-checked server-side, and a
    // non-member gets 404 rather than 403 so the reply can't confirm a private
    // channel exists.
    @GET("api/chat/rooms/{id}/photos")
    suspend fun forRoom(
        @Path("id") roomId: String,
        @Query("cursor") cursor: String?,
    ): RoomPhotoPage

    // Show or hide a photo on your own profile. Owner-only. Governs the
    // gallery, NOT the message it was shared into.
    @PATCH("api/media/{id}")
    suspend fun setVisibility(
        @Path("id") assetId: String,
        @Body body: VisibilityRequest,
    ): Photo

    // Owner-only, and stronger than hiding: the file goes, so anywhere the
    // photo was shared is left with a broken picture.
    @DELETE("api/media/{id}")
    suspend fun delete(@Path("id") assetId: String)

    // Who's in this photo. 404 for a photo the caller can't see — the same
    // answer as "no such photo", so the reply can't confirm one exists.
    @GET("api/media/{id}/people")
    suspend fun people(@Path("id") assetId: String): PhotoPeoplePage

    // The picker's names, already filtered to people who can see this photo.
    @GET("api/media/{id}/people/candidates")
    suspend fun peopleCandidates(
        @Path("id") assetId: String,
        @Query("q") query: String?,
    ): PhotoCandidates

    // Say someone is in this photo. 403 `cannot_add` if they can't see it or
    // don't exist — one answer for both on purpose — and 409 if they have
    // already been answered for.
    @POST("api/media/{id}/people")
    suspend fun addPerson(
        @Path("id") assetId: String,
        @Body body: AddPersonRequest,
    ): PhotoPerson

    // Permanent: the server tombstones the entry so nobody can re-add them.
    @DELETE("api/media/{id}/people/{userId}")
    suspend fun removePerson(
        @Path("id") assetId: String,
        @Path("userId") userId: String,
    )
}

// Soundboards. Firing a clip publishes a realtime frame to the CALL's
// participants — there is no server in the voice media path (P2P mesh), so the
// frame is the delivery and each client plays the file itself.
interface SoundboardApi {
    @GET("api/soundboard")
    suspend fun list(): SoundboardPage

    @POST("api/soundboard")
    suspend fun add(
        @Body body: AddClipRequest,
    ): SoundClip

    @DELETE("api/soundboard/{id}")
    suspend fun remove(
        @Path("id") clipId: String,
    )

    // 202 with no body: the point is the frame, which reaches the caller too.
    @POST("api/soundboard/{id}/play")
    suspend fun play(
        @Path("id") clipId: String,
        @Body body: PlayClipRequest,
    )
}

interface ReactionsApi {
    // Toggle a reaction; returns the target's full updated reaction summary.
    @POST("api/reactions")
    suspend fun toggle(
        @Body body: ReactionRequest,
    ): ReactionResult

    // Who put one emoji there, oldest first — asked on long-press, never
    // carried on the summary. Needs the same standing reacting needs, so an
    // outsider holding a message id gets a 404 rather than a member list.
    // Your gold-star hand: left this week, and when the next comes back.
    @GET("api/reactions/gold-stars")
    suspend fun goldStars(): GoldStarHand

    @GET("api/reactions/reactors")
    suspend fun reactors(
        @Query("target_type") targetType: String,
        @Query("target_id") targetId: String,
        @Query("emoji") emoji: String,
    ): Reactors
}

interface PollsApi {
    // Vote (option_ids replaces the voter's selections); returns the updated poll.
    @POST("api/polls/{id}/vote")
    suspend fun vote(
        @Path("id") id: String,
        @Body body: PollVoteRequest,
    ): PollSummary

    // Close the poll early (the asker only); returns the closed poll.
    @POST("api/polls/{id}/close")
    suspend fun close(@Path("id") id: String): PollSummary

    // A closed scheduling poll's date becomes a calendar event (the asker only).
    @POST("api/polls/{id}/promote")
    suspend fun promote(
        @Path("id") id: String,
        @Body body: PollPromoteRequest,
    ): PollPromoted
}

interface SearchApi {
    // Grouped multi-type search — a capped bucket per kind (posts/people/groups/
    // events/chat) in one round trip, for the inline typeahead. `types` is a
    // comma list; `limit` caps each bucket.
    @GET("api/search")
    suspend fun searchAll(
        @Query("q") q: String,
        @Query("types") types: String,
        @Query("limit") limit: Int,
    ): SearchResults

    // One kind, offset-paginated — the "See all" focused view. One typed method
    // per bucket (Retrofit needs a concrete response type); `type` selects it.
    @GET("api/search")
    suspend fun searchPostsPage(
        @Query("q") q: String,
        @Query("type") type: String,
        @Query("offset") offset: Int,
        @Query("limit") limit: Int,
    ): PostSearchPage

    @GET("api/search")
    suspend fun searchPeoplePage(
        @Query("q") q: String,
        @Query("type") type: String,
        @Query("offset") offset: Int,
        @Query("limit") limit: Int,
    ): PeopleSearchPage

    @GET("api/search")
    suspend fun searchGroupsPage(
        @Query("q") q: String,
        @Query("type") type: String,
        @Query("offset") offset: Int,
        @Query("limit") limit: Int,
    ): GroupSearchPage

    @GET("api/search")
    suspend fun searchEventsPage(
        @Query("q") q: String,
        @Query("type") type: String,
        @Query("offset") offset: Int,
        @Query("limit") limit: Int,
    ): EventSearchPage

    @GET("api/search")
    suspend fun searchMessagesPage(
        @Query("q") q: String,
        @Query("type") type: String,
        @Query("offset") offset: Int,
        @Query("limit") limit: Int,
    ): MessageSearchPage
}

/** The review surface — "while you were away".
 *
 *  Two ways in and no third: a burst the engagement job found on its own, and
 *  a post a trusted human vouched for. Both are read-only here; promoting a
 *  burst goes through the promotions endpoint, and clearing a highlight is a
 *  moderator action the app doesn't offer yet.
 */
interface ReviewApi {
    @GET("api/highlights")
    suspend fun highlights(): HighlightPage

    // Deliberately unpaginated server-side: the answer to "I don't have time
    // to catch up" is a short honest list, not an endless one.
    @GET("api/bursts/missed")
    suspend fun missedBursts(): BurstPage
}

// Deciding on proposed spaces, kept apart from browsing and managing them —
// the same seam GroupOffersRepository draws for entry negotiation, and what
// keeps both interfaces under detekt's ceiling.
interface GroupReviewApi {
    // Groups that may already cover a proposal. Called live from the create
    // form; returns empty for a name under 2 characters.
    @GET("api/groups/similar")
    suspend fun similar(
        @Query("name") name: String,
        @Query("description") description: String?,
    ): SimilarGroups

    // The review queue, each proposal beside what it resembles.
    @GET("api/groups/pending")
    suspend fun pending(): PendingGroups

    // Approve or reject a proposal. Rejection requires a reason.
    @POST("api/groups/{id}/review")
    suspend fun review(
        @Path("id") id: String,
        @Body body: GroupReview,
    ): Group

}

/** A space's channels. Owner-only server side; a space must always keep one,
 *  so deleting the last returns 409 `last_channel`.
 *
 *  Split from [GroupsApi], which detekt caps at eleven functions — and the line
 *  is the same one GroupOffersRepository already draws: browsing a space and
 *  changing its shape are different jobs. */
interface GroupChannelsApi {
    @POST("api/groups/{id}/channels")
    suspend fun create(
        @Path("id") id: String,
        @Body body: ChannelName,
    ): GroupChannel

    @PATCH("api/groups/channels/{roomId}")
    suspend fun rename(
        @Path("roomId") roomId: String,
        @Body body: ChannelName,
    ): GroupChannel

    @DELETE("api/groups/channels/{roomId}")
    suspend fun delete(
        @Path("roomId") roomId: String,
    )

    /** Owner only. The response carries the reordered list, discarded here —
     *  the space's own screen reloads, and a second copy of the channel list
     *  would be a second answer to what channels exist. */
    @PATCH("api/groups/{id}/channels/order")
    suspend fun reorder(
        @Path("id") id: String,
        @Body body: ChannelOrderBody,
    )
}

interface GroupsApi {
    @GET("api/groups")
    suspend fun list(): GroupPage

    @POST("api/groups")
    suspend fun create(
        @Body body: GroupCreate,
    ): Group

    @GET("api/groups/{id}")
    suspend fun get(
        @Path("id") id: String,
    ): Group

    @PATCH("api/groups/{id}")
    suspend fun update(
        @Path("id") id: String,
        @Body body: GroupUpdate,
    ): Group

    // The space's picture (multipart "file"); returns the updated space.
    @Multipart
    @POST("api/groups/{id}/avatar")
    suspend fun uploadAvatar(
        @Path("id") id: String,
        @Part part: MultipartBody.Part,
    ): Group

    @DELETE("api/groups/{id}")
    suspend fun delete(
        @Path("id") id: String,
    )

    @POST("api/groups/{id}/join")
    suspend fun join(
        @Path("id") id: String,
    ): Group

    @DELETE("api/groups/{id}/membership")
    suspend fun leave(
        @Path("id") id: String,
    )

    @PATCH("api/groups/{id}/membership")
    suspend fun setMuted(
        @Path("id") id: String,
        @Body body: MembershipUpdate,
    ): Group

    @DELETE("api/groups/{id}/members/{targetId}")
    suspend fun removeMember(
        @Path("id") id: String,
        @Path("targetId") targetId: String,
    )

    /** Hand the space to somebody already in it. The current owner may, and so
     *  may an instance admin — which is the only way to unstick a space whose
     *  owner is suspended or gone. Response discarded: the screen reloads the
     *  space, and `role` is what changed. */
    @POST("api/groups/{id}/owner")
    suspend fun transferOwnership(
        @Path("id") id: String,
        @Body body: NewOwner,
    )
}

/** Getting into a space is an agreement in both directions: an owner's
 *  invitation and a member's join request each wait until the other side
 *  answers. Split from GroupsApi because negotiating entry is a different job
 *  from browsing and managing a space. */
interface GroupOffersApi {
    // Invite someone. Creates an OFFER, not a membership. The old
    // POST .../members wrote the membership outright, which let anyone put
    // their posts in a stranger's feed by adding them to a group they never
    // agreed to join; the server deleted that path.
    @POST("api/groups/{id}/invitations")
    suspend fun invite(
        @Path("id") id: String,
        @Body body: GroupInviteRequest,
    ): GroupStatusAck

    // What the viewer is being asked to join.
    @GET("api/groups/invitations")
    suspend fun invitations(): GroupInvitationPage

    @POST("api/groups/invitations/{invitationId}")
    suspend fun answerInvitation(
        @Path("invitationId") invitationId: String,
        @Body body: GroupAnswer,
    )

    // The mirror: asking to be let into a `request`-policy space.
    @POST("api/groups/{id}/requests")
    suspend fun requestJoin(
        @Path("id") id: String,
        @Body body: GroupJoinAsk,
    ): GroupStatusAck

    @GET("api/groups/{id}/requests")
    suspend fun joinRequests(
        @Path("id") id: String,
    ): GroupJoinRequestPage

    @POST("api/groups/requests/{requestId}")
    suspend fun answerJoinRequest(
        @Path("requestId") requestId: String,
        @Body body: GroupAnswer,
    ): GroupStatusAck
}

interface ChatApi {
    // The viewer's rooms (DMs + standing), each with last message + unread count.
    @GET("api/chat/rooms")
    suspend fun rooms(): RoomsPage

    // The unread conversations this member's notify levels let interrupt them,
    // with their newest messages: what the notification shade shows.
    @GET("api/chat/rooms/alerts")
    suspend fun conversationAlerts(): ConversationAlertsPage

    // A room's messages, newest-first; keyset-paginate older via [cursor].
    //
    // [until] asks the server to read back far enough to include that message
    // instead of taking one page — what a jump-to-message needs, in one request
    // rather than a page at a time. Bounded server-side; see `reached`.
    @GET("api/chat/rooms/{id}/messages")
    suspend fun messages(
        @Path("id") id: String,
        @Query("cursor") cursor: String?,
        @Query("until") until: String? = null,
    ): MessagesPage

    // Send a message; returns the created message (also broadcast over the WS).
    @POST("api/chat/rooms/{id}/messages")
    suspend fun send(
        @Path("id") id: String,
        @Body body: SendMessageRequest,
    ): ChatMessage

    // Mark the room read up to now (clears its unread count; broadcasts a receipt).
    @POST("api/chat/rooms/{id}/read")
    suspend fun markRead(
        @Path("id") id: String,
    )

    // Other members' read-up-to markers (self excluded); seeds the "Seen" label.
    @GET("api/chat/rooms/{id}/receipts")
    suspend fun receipts(
        @Path("id") id: String,
    ): ReceiptsResponse

    // Messages pinned in this room, newest pin first. Polls carry their options
    // here — a pinned question with no way to answer it defeats the pin.
    @GET("api/chat/rooms/{id}/pinned")
    suspend fun pinned(
        @Path("id") id: String,
    ): MessageList

    // Every live reply quoting this message, oldest first, one level deep. A
    // LENS: these same rows stay in the timeline where they were said.
    @GET("api/chat/messages/{id}/replies")
    suspend fun replies(
        @Path("id") id: String,
    ): MessageList

    // Edit your own message; returns the updated message (also broadcast).
    @PUT("api/chat/messages/{id}")
    suspend fun edit(
        @Path("id") id: String,
        @Body body: EditMessageRequest,
    ): ChatMessage

    // Soft-delete your own message (also broadcast).
    @DELETE("api/chat/messages/{id}")
    suspend fun delete(
        @Path("id") id: String,
    )

    // Pin/unpin a message (moderators only); returns the updated message.
    @POST("api/chat/messages/{id}/pin")
    suspend fun pin(
        @Path("id") id: String,
        @Body body: PinMessageRequest,
    ): ChatMessage
}

/** Room-management + search endpoints, split from ChatApi to stay within the
 *  per-interface method budget as room features grow. */
interface ChatRoomsApi {
    // Create a DM (find-or-create) or a standing room; returns the room.
    @POST("api/chat/rooms")
    suspend fun createRoom(
        @Body body: CreateRoomRequest,
    ): ChatRoom

    // How much this room may interrupt the viewer: all | mentions | none.
    @POST("api/chat/rooms/{id}/notify-level")
    suspend fun setNotifyLevel(
        @Path("id") id: String,
        @Body body: NotifyLevelRequest,
    )

    // Pin/unpin a room to the top of the viewer's list.
    @POST("api/chat/rooms/{id}/pin")
    suspend fun setPin(
        @Path("id") id: String,
        @Body body: RoomPinRequest,
    )

    // Clear every unread at once. `rooms` counts the conversations that actually
    // went quiet, not every room you belong to. Broadcasts no receipts, unlike
    // the per-room call in ChatApi — one tap would otherwise wake every member
    // of every room you are in.
    @POST("api/chat/rooms/read")
    suspend fun markAllRead(): MarkAllReadResponse

    // Reorder the viewer's pinned rooms.
    @POST("api/chat/rooms/pins/reorder")
    suspend fun reorderPins(
        @Body body: ReorderPinsRequest,
    )

    // Leave a room (not allowed for mandatory auto-join rooms).
    @DELETE("api/chat/rooms/{id}/membership")
    suspend fun leave(
        @Path("id") id: String,
    )

    // Message search does NOT live here. It is one bucket of the unified
    // GET api/search (SearchApi.searchMessagesPage), which pages by offset and
    // reports a total.
}

interface NotificationsApi {
    @GET("api/notifications")
    suspend fun list(
        @Query("cursor") cursor: String?,
    ): NotificationPage

    // Unread count for the top-bar badge.
    @GET("api/notifications/unread_count")
    suspend fun unreadCount(): UnreadCount

    // Mark read (ids null = all).
    @POST("api/notifications/read")
    suspend fun markRead(
        @Body body: MarkReadRequest,
    )
}

interface EventsApi {
    // Upcoming events — community (group null) or a group's — within [from, to]
    // (defaults now → +1yr). Recurring series are occurrence-expanded server-side.
    @GET("api/events")
    suspend fun list(
        @Query("group") group: String?,
        @Query("from") from: String?,
        @Query("to") to: String?,
    ): EventPage

    // Create an event; returns the created event summary.
    @POST("api/events")
    suspend fun create(
        @Body body: CreateEventInput,
    ): EventSummary

    // Edit an event's basic fields (manager only); returns the updated summary.
    @PATCH("api/events/{id}")
    suspend fun update(
        @Path("id") id: String,
        @Body body: EventUpdate,
    ): EventSummary

    // Single event with attendees + the viewer's capabilities.
    @GET("api/events/{id}")
    suspend fun get(
        @Path("id") id: String,
    ): EventDetail

    // Set the viewer's RSVP (going | maybe | declined).
    @PUT("api/events/{id}/rsvp")
    suspend fun rsvp(
        @Path("id") id: String,
        @Body body: RsvpRequest,
    )

    // Clear the viewer's RSVP.
    @DELETE("api/events/{id}/rsvp")
    suspend fun clearRsvp(
        @Path("id") id: String,
    )

    // Delete an event (manager only).
    @DELETE("api/events/{id}")
    suspend fun delete(
        @Path("id") id: String,
    )

    // Cancel one occurrence of a recurring series (manager only).
    @POST("api/events/{id}/skip")
    suspend fun skip(
        @Path("id") id: String,
        @Body body: SkipRequest,
    )
}
