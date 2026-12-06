package com.fabledsword.roundtable.auth

import com.fabledsword.roundtable.models.wire.SelfUser

/**
 * The server's delegatable capability set — a mirror of `auth/capabilities.py`
 * on the Roundtable backend. `is_admin` implicitly holds every capability; the
 * sensitive powers (manage users, site settings, role management) are NOT
 * capabilities and stay admin-only, so they are intentionally absent here.
 */
object Capabilities {
    const val MODERATE_CONTENT = "moderate_content" // hard-delete content; pin/lock; pin messages
    const val MODERATE_USERS = "moderate_users" // suspend / unsuspend members; review appeals
    const val MANAGE_ROOMS = "manage_rooms" // standing chat room CRUD
    const val MANAGE_EMOJI = "manage_emoji" // custom emoji
    const val MANAGE_RULES = "manage_rules" // community rules CRUD + ordering
}

/** True if this user may exercise [capability] — admins hold every capability. */
fun SelfUser.can(capability: String): Boolean =
    isAdmin || capability in capabilities

/**
 * Whether to offer a moderation surface at all.
 *
 * The three queues are gated separately — reports on `moderate_content`,
 * appeals on `moderate_users`, handle requests on being an admin outright — so
 * this is the OR of them, and each queue still checks its own. A moderator who
 * holds one capability sees the surface with one tab on it, which is the right
 * answer: a surface shows what the viewer can act on.
 */
fun SelfUser.canModerateSomething(): Boolean =
    isAdmin ||
        can(Capabilities.MODERATE_CONTENT) ||
        can(Capabilities.MODERATE_USERS)
