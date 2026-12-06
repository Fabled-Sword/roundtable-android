package com.fabledsword.roundtable.nav

import androidx.navigation.NavHostController
import com.fabledsword.roundtable.notifications.NotificationTarget

/**
 * Where tapping a notification goes. Its own file so the nav graph's builder
 * functions stay under detekt's length limit as destinations are added.
 */
internal fun NavHostController.openNotification(target: NotificationTarget) {
    when (target) {
        is NotificationTarget.Post -> navigate(PostDetail(target.id, target.messageId))
        is NotificationTarget.Group -> navigate(GroupDetail(target.id))
        // No title: a notification link knows the room, not what it is called.
        // ChatRoomViewModel fills it in from the room list.
        is NotificationTarget.Room -> navigate(ChatRoomView(roomId = target.id, messageId = target.messageId))
        // Blank handle means your own profile, where badges and level live.
        NotificationTarget.OwnProfile -> navigate(UserProfile())
        NotificationTarget.Settings -> navigate(Settings)
        NotificationTarget.Moderation -> navigate(Moderation)
    }
}
