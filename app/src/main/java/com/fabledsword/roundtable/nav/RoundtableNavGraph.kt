package com.fabledsword.roundtable.nav

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.fabledsword.roundtable.ui.auth.JoinScreen
import com.fabledsword.roundtable.ui.auth.LoginScreen
import com.fabledsword.roundtable.ui.auth.ServerUrlScreen
import com.fabledsword.roundtable.ui.auth.SuspendedScreen
import com.fabledsword.roundtable.ui.calendar.CalendarScreen
import com.fabledsword.roundtable.ui.calendar.CreateEventScreen
import com.fabledsword.roundtable.ui.chat.AskPollScreen
import com.fabledsword.roundtable.ui.chat.ChatRoomScreen
import com.fabledsword.roundtable.ui.chat.PersonNav
import com.fabledsword.roundtable.ui.chat.ChatScreen
import com.fabledsword.roundtable.ui.chat.NewChatScreen
import com.fabledsword.roundtable.ui.chat.NewGroupScreen
import com.fabledsword.roundtable.ui.eventdetail.EventDetailScreen
import com.fabledsword.roundtable.ui.feed.FeedScreen
import com.fabledsword.roundtable.ui.groups.AddMembersScreen
import com.fabledsword.roundtable.ui.groups.CreateGroupScreen
import com.fabledsword.roundtable.ui.groups.GroupDetailScreen
import com.fabledsword.roundtable.ui.moderation.ModerationScreen
import com.fabledsword.roundtable.ui.groups.GroupEventNav
import com.fabledsword.roundtable.ui.groups.GroupReviewScreen
import com.fabledsword.roundtable.ui.groups.GroupFeedScreen
import com.fabledsword.roundtable.ui.groups.GroupsScreen
import com.fabledsword.roundtable.ui.invites.InvitesScreen
import com.fabledsword.roundtable.ui.notifications.NotificationsScreen
import com.fabledsword.roundtable.ui.photos.RoomGalleryScreen
import com.fabledsword.roundtable.ui.postdetail.PostDetailScreen
import com.fabledsword.roundtable.ui.profile.ProfileScreen
import com.fabledsword.roundtable.ui.promote.PromoteScreen
import com.fabledsword.roundtable.ui.rules.RulesScreen
import com.fabledsword.roundtable.ui.welcome.WelcomeScreen
import com.fabledsword.roundtable.ui.search.SearchResultsScreen
import com.fabledsword.roundtable.ui.search.SearchScreen
import com.fabledsword.roundtable.ui.settings.SettingsScreen
import com.fabledsword.roundtable.ui.shell.HeaderActions
import com.fabledsword.roundtable.ui.tag.StreamFilterScreen
import com.fabledsword.roundtable.ui.userprofile.MemberProfileScreen

@Composable
fun RoundtableNavGraph(
    navController: NavHostController,
    startDestination: Any,
    // Opens the shell's drawer. Threaded down rather than reached for, because
    // the drawer lives above the graph and the top bars live inside it.
    onOpenDrawer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    NavHost(navController = navController, startDestination = startDestination, modifier = modifier) {
        authDestinations(navController)
        composable<Promoted> {
            FeedScreen(
                header = headerActions(navController, onOpenDrawer),
                onOpenRules = { navController.navigate(Rules) },
                onOpenPost = { postId -> navController.navigate(PostDetail(postId)) },
                onOpenTag = { tag -> navController.navigate(StreamFilter(tag = tag, label = "#$tag")) },
                onOpenUser = { handle -> navController.navigate(UserProfile(handle)) },
                onOpenRoom = { roomId, title -> navController.navigate(ChatRoomView(roomId, title)) },
                onFilterRoom = { roomId, label ->
                    navController.navigate(StreamFilter(roomId = roomId, label = label))
                },
                onOpenEvent = { eventId -> navController.navigate(EventView(eventId)) },
            )
        }
        accountDestinations(navController, onOpenDrawer)
        groupDestinations(navController, onOpenDrawer)
        eventDestinations(navController, onOpenDrawer)
        contentDestinations(navController)
        chatDestinations(navController, onOpenDrawer)
        fromRoomDestinations(navController)
    }
}

private fun NavGraphBuilder.chatDestinations(
    navController: NavHostController,
    onOpenDrawer: () -> Unit,
) {
    composable<Chat> {
        ChatScreen(
            header = headerActions(navController, onOpenDrawer),
            onOpenRoom = { roomId, title -> navController.navigate(ChatRoomView(roomId, title)) },
            onNewDm = { navController.navigate(NewChat) },
            onNewGroup = { navController.navigate(NewGroup) },
            onOpenPromoted = { navController.navigate(Promoted) },
            onOpenGroup = { groupId -> navController.navigate(GroupDetail(groupId)) },
        )
    }
    composable<ChatRoomView> {
        ChatRoomScreen(
            onBack = { navController.popBackStack() },
            onPromote = { roomId, messageId -> navController.navigate(Promote(roomId, messageId)) },
            onAskPoll = { roomId -> navController.navigate(AskPoll(roomId)) },
            onOpenGallery = { roomId, title -> navController.navigate(RoomGallery(roomId, title)) },
            // A forwarded quotation links back to where it was said. Pushed
            // rather than replacing, so Back returns to the message that quoted
            // it — following a quote should be undoable in one gesture.
            onOpenMessage = { roomId, messageId ->
                navController.navigate(ChatRoomView(roomId, messageId = messageId))
            },
            onOpenEvent = { eventId -> navController.navigate(EventView(eventId)) },
            onOpenPost = { postId -> navController.navigate(PostDetail(postId)) },
            // Tapping a face in the transcript. The DM is pushed rather than
            // replacing the room: you were mid-conversation, and Back should
            // return you to the thing that made you want to message them.
            personNav = PersonNav(
                onOpenProfile = { handle -> navController.navigate(UserProfile(handle)) },
                onOpenRoom = { roomId, title -> navController.navigate(ChatRoomView(roomId, title)) },
            ),
        )
    }
    composable<RoomGallery> {
        RoomGalleryScreen(onBack = { navController.popBackStack() })
    }
    composable<NewChat> {
        NewChatScreen(
            onBack = { navController.popBackStack() },
            onOpenRoom = { roomId, title ->
                // Replace the search screen so Back from the room returns to the list.
                navController.navigate(ChatRoomView(roomId, title)) {
                    popUpTo(NewChat) { inclusive = true }
                }
            },
        )
    }
    composable<NewGroup> {
        NewGroupScreen(
            onBack = { navController.popBackStack() },
            onOpenRoom = { roomId, title ->
                navController.navigate(ChatRoomView(roomId, title)) {
                    popUpTo(NewGroup) { inclusive = true }
                }
            },
        )
    }
}

// The two things you can start FROM a message: asking the channel a question,
// and promoting a stretch of the conversation. Both return to the room — you
// were mid-conversation, and what you made is already on its way there.
private fun NavGraphBuilder.fromRoomDestinations(navController: NavHostController) {
    composable<AskPoll> {
        AskPollScreen(
            onBack = { navController.popBackStack() },
            // The poll arrives over the socket and pins itself.
            onAsked = { navController.popBackStack() },
        )
    }
    composable<Promote> {
        PromoteScreen(
            onBack = { navController.popBackStack() },
            // The new card is already waiting in the stream via the feed bus.
            onPromoted = { navController.popBackStack() },
        )
    }
}

// Shared top-header actions for the drawer destinations: the menu button,
// search and notifications. Your profile and settings are in the drawer's
// identity card.
private fun headerActions(navController: NavHostController, onOpenDrawer: () -> Unit) =
    HeaderActions(
        onMenu = onOpenDrawer,
        onSearch = { navController.navigate(Search) },
        onNotifications = { navController.navigate(Notifications) },
    )

private fun NavGraphBuilder.eventDestinations(
    navController: NavHostController,
    onOpenDrawer: () -> Unit,
) {
    composable<Calendar> { entry ->
        val groupId = entry.toRoute<Calendar>().groupId
        CalendarScreen(
            header = headerActions(navController, onOpenDrawer),
            // Only the GROUP calendar uses this; the community one is a drawer
            // destination and wears the hamburger instead.
            onBack = { navController.popBackStack() },
            onCreateEvent = { navController.navigate(CreateEvent(groupId = groupId)) },
            onOpenEvent = { eventId, occ -> navController.navigate(EventView(eventId, occ)) },
        )
    }
    composable<CreateEvent> {
        CreateEventScreen(
            onCreated = { navController.popBackStack() },
            onCancel = { navController.popBackStack() },
        )
    }
    composable<EventView> {
        EventDetailScreen(
            onBack = { navController.popBackStack() },
            onEdit = { eventId -> navController.navigate(CreateEvent(eventId = eventId)) },
            onDeleted = { navController.popBackStack() },
        )
    }
}

private fun NavGraphBuilder.contentDestinations(navController: NavHostController) {
    composable<Search> {
        SearchScreen(
            onBack = { navController.popBackStack() },
            onOpenPost = { postId, replyId -> navController.navigate(PostDetail(postId, replyId)) },
            onOpenUser = { handle -> navController.navigate(UserProfile(handle)) },
            onOpenGroup = { groupId -> navController.navigate(GroupDetail(groupId)) },
            onOpenEvent = { eventId -> navController.navigate(EventView(eventId)) },
            onOpenRoom = { roomId, title -> navController.navigate(ChatRoomView(roomId, title)) },
            onSeeAll = { q, type -> navController.navigate(SearchResultsView(q, type)) },
        )
    }
    composable<SearchResultsView> {
        SearchResultsScreen(
            onBack = { navController.popBackStack() },
            onOpenPost = { postId, replyId -> navController.navigate(PostDetail(postId, replyId)) },
            onOpenUser = { handle -> navController.navigate(UserProfile(handle)) },
            onOpenGroup = { groupId -> navController.navigate(GroupDetail(groupId)) },
            onOpenEvent = { eventId -> navController.navigate(EventView(eventId)) },
            onOpenRoom = { roomId, title -> navController.navigate(ChatRoomView(roomId, title)) },
        )
    }
    composable<StreamFilter> {
        StreamFilterScreen(
            onBack = { navController.popBackStack() },
            onOpenPost = { postId -> navController.navigate(PostDetail(postId)) },
            onOpenTag = { tag -> navController.navigate(StreamFilter(tag = tag, label = "#$tag")) },
            onOpenUser = { handle -> navController.navigate(UserProfile(handle)) },
            onOpenRoom = { roomId, title -> navController.navigate(ChatRoomView(roomId, title)) },
            onFilterRoom = { roomId, label ->
                navController.navigate(StreamFilter(roomId = roomId, label = label))
            },
            onOpenEvent = { eventId -> navController.navigate(EventView(eventId)) },
        )
    }
    composable<PostDetail> {
        PostDetailScreen(
            onBack = { navController.popBackStack() },
            onOpenTag = { tag -> navController.navigate(StreamFilter(tag = tag, label = "#$tag")) },
            onOpenUser = { handle -> navController.navigate(UserProfile(handle)) },
            onOpenRoom = { roomId, title -> navController.navigate(ChatRoomView(roomId, title)) },
            onFilterRoom = { roomId, label ->
                navController.navigate(StreamFilter(roomId = roomId, label = label))
            },
            onOpenEvent = { eventId -> navController.navigate(EventView(eventId)) },
        )
    }
}

private fun NavGraphBuilder.accountDestinations(
    navController: NavHostController,
    onOpenDrawer: () -> Unit,
) {
    composable<Profile> {
        ProfileScreen(
            onBack = { navController.popBackStack() },
            onOpenSettings = { navController.navigate(Settings) },
        )
    }
    // Reached from the drawer, and only by somebody holding one of the three
    // moderation gates — see AppShell's Destination.moderatorOnly.
    composable<Moderation> {
        ModerationScreen(header = headerActions(navController, onOpenDrawer))
    }
    composable<Settings> {
        SettingsScreen(
            onBack = { navController.popBackStack() },
            onSignedOut = {
                navController.navigate(ServerUrl) {
                    popUpTo<Chat> { inclusive = true }
                }
            },
        )
    }
    composable<Notifications> {
        NotificationsScreen(
            onBack = { navController.popBackStack() },
            onOpen = { target -> navController.openNotification(target) },
        )
    }
    composable<Welcome> {
        WelcomeScreen(header = headerActions(navController, onOpenDrawer))
    }
    composable<Rules> {
        RulesScreen(header = headerActions(navController, onOpenDrawer))
    }
    composable<Invites> {
        InvitesScreen(header = headerActions(navController, onOpenDrawer))
    }
    composable<UserProfile> {
        MemberProfileScreen(
            onBack = { navController.popBackStack() },
            // Message opens the DM; a shared channel opens itself. Same lambda,
            // because from this screen both are "go to that conversation".
            onOpenRoom = { roomId, title -> navController.navigate(ChatRoomView(roomId, title)) },
            onOpenPost = { postId -> navController.navigate(PostDetail(postId)) },
            onEditProfile = { navController.navigate(Profile) },
            onOpenSettings = { navController.navigate(Settings) },
        )
    }
}

private fun NavGraphBuilder.groupDestinations(
    navController: NavHostController,
    onOpenDrawer: () -> Unit,
) {
    composable<Groups> {
        GroupsScreen(
            header = headerActions(navController, onOpenDrawer),
            onOpenGroup = { groupId -> navController.navigate(GroupDetail(groupId)) },
            onCreateGroup = { navController.navigate(CreateGroup()) },
            onReviewGroups = { navController.navigate(GroupReview) },
        )
    }
    composable<GroupReview> {
        GroupReviewScreen(onBack = { navController.popBackStack() })
    }
    composable<CreateGroup> { entry ->
        val editing = entry.toRoute<CreateGroup>().editGroupId != null
        CreateGroupScreen(
            onBack = { navController.popBackStack() },
            onDone = { groupId ->
                // Edit: return to the existing detail (it reloads on resume).
                // Create: replace the form with the new group's detail.
                if (editing) {
                    navController.popBackStack()
                } else {
                    navController.navigate(GroupDetail(groupId)) {
                        popUpTo<CreateGroup> { inclusive = true }
                    }
                }
            },
        )
    }
    composable<GroupDetail> {
        GroupDetailScreen(
            onBack = { navController.popBackStack() },
            onOpenUser = { handle -> navController.navigate(UserProfile(handle)) },
            onOpenFeed = { groupId, groupName -> navController.navigate(GroupFeed(groupId, groupName)) },
            onEditGroup = { groupId -> navController.navigate(CreateGroup(editGroupId = groupId)) },
            onAddMembers = { groupId -> navController.navigate(AddMembers(groupId)) },
            onDeleted = { navController.popBackStack() },
            onOpenRoom = { roomId, title -> navController.navigate(ChatRoomView(roomId, title)) },
            eventNav = GroupEventNav(
                onOpenEvent = { eventId, occ -> navController.navigate(EventView(eventId, occ)) },
                onNewEvent = { groupId -> navController.navigate(CreateEvent(groupId = groupId)) },
                onOpenCalendar = { groupId -> navController.navigate(Calendar(groupId = groupId)) },
            ),
        )
    }
    composable<AddMembers> {
        AddMembersScreen(onBack = { navController.popBackStack() })
    }
    composable<GroupFeed> {
        GroupFeedScreen(
            onBack = { navController.popBackStack() },
            onOpenPost = { postId -> navController.navigate(PostDetail(postId)) },
            onOpenTag = { tag -> navController.navigate(StreamFilter(tag = tag, label = "#$tag")) },
            onOpenUser = { handle -> navController.navigate(UserProfile(handle)) },
            onOpenRoom = { roomId, title -> navController.navigate(ChatRoomView(roomId, title)) },
            onFilterRoom = { roomId, label ->
                navController.navigate(StreamFilter(roomId = roomId, label = label))
            },
            onOpenEvent = { eventId -> navController.navigate(EventView(eventId)) },
        )
    }
}

private fun NavGraphBuilder.authDestinations(navController: NavHostController) {
    composable<ServerUrl> {
        ServerUrlScreen(
            onContinue = {
                navController.navigate(Login) {
                    popUpTo<ServerUrl> { inclusive = true }
                }
            },
        )
    }
    composable<Login> {
        LoginScreen(
            // A suspension confines a sign-in rather than refusing it, so a
            // successful login can still land somewhere that is not the app.
            onSignedIn = { suspended ->
                navController.navigate(if (suspended) Suspended else Chat) {
                    popUpTo<Login> { inclusive = true }
                }
            },
        )
    }
    // Signed in and allowed nothing else. Everything is popped behind it: there
    // is no back stack out of a suspension, only sign-out.
    composable<Suspended> {
        SuspendedScreen(
            onSignedOut = {
                navController.navigate(Login) {
                    popUpTo<Suspended> { inclusive = true }
                }
            },
        )
    }
    composable<Join> {
        JoinScreen(
            onJoined = {
                navController.navigate(Chat) {
                    popUpTo<Join> { inclusive = true }
                }
            },
            onCancel = {
                navController.navigate(Login) {
                    popUpTo<Join> { inclusive = true }
                }
            },
        )
    }
}
