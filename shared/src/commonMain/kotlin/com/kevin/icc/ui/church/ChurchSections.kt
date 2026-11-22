package com.kevin.icc.ui.church

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ContactPhone
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.FamilyRestroom
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.PersonAddAlt
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material.icons.outlined.PhoneInTalk
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.outlined.Summarize
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.ui.graphics.vector.ImageVector
import com.kevin.icc.core.config.PROD_BASE_URL
import iccmobile.shared.generated.resources.*
import org.jetbrains.compose.resources.StringResource

/** A site page shown in the web view, until a mobile API lets us build it natively. */
data class ChurchSection(val titleRes: StringResource, val icon: ImageVector, val path: String) {
    /** Always the production site: both app flavors use the production API. */
    val url: String get() = PROD_BASE_URL + path
}

data class ChurchSectionGroup(val titleRes: StringResource, val sections: List<ChurchSection>)

/** Site sections with no mobile API yet (surveyed on 2026-11-22 with an admin account). */
val churchSectionGroups: List<ChurchSectionGroup> = listOf(
    ChurchSectionGroup(
        Res.string.church_group_members, listOf(
            ChurchSection(Res.string.church_members, Icons.Outlined.Groups, "/admin/users"),
            ChurchSection(Res.string.church_birthdays, Icons.Outlined.Cake, "/admin/anniversaires"),
            ChurchSection(Res.string.church_members_stats, Icons.Outlined.QueryStats, "/admin/members/stats")
        )
    ),
    ChurchSectionGroup(
        Res.string.church_group_integration, listOf(
            ChurchSection(Res.string.church_newcomers, Icons.Outlined.PersonAddAlt, "/admin/nouveaux"),
            ChurchSection(Res.string.church_follow_ups, Icons.Outlined.TrackChanges, "/admin/follow-ups"),
            ChurchSection(Res.string.church_newcomers_stats, Icons.Outlined.Insights, "/admin/nouveaux/statistiques")
        )
    ),
    ChurchSectionGroup(
        Res.string.church_group_families, listOf(
            ChurchSection(Res.string.church_families, Icons.Outlined.FamilyRestroom, "/admin/disciple-families"),
            ChurchSection(Res.string.church_without_family, Icons.Outlined.PersonOff, "/admin/users/sans-famille-de-disciples")
        )
    ),
    ChurchSectionGroup(
        Res.string.church_group_calls, listOf(
            ChurchSection(Res.string.church_my_calls, Icons.Outlined.Call, "/admin/mes-appels"),
            ChurchSection(Res.string.church_family_calls, Icons.Outlined.PhoneInTalk, "/admin/follow-ups/familles"),
            ChurchSection(Res.string.church_to_contact, Icons.Outlined.ContactPhone, "/admin/attendance/a-contacter"),
            ChurchSection(Res.string.church_to_encourage, Icons.Outlined.FavoriteBorder, "/admin/attendance/a-encourager")
        )
    ),
    ChurchSectionGroup(
        Res.string.church_group_services, listOf(
            ChurchSection(Res.string.church_services, Icons.Outlined.Event, "/admin/services"),
            ChurchSection(Res.string.church_attendance_detail, Icons.Outlined.Summarize, "/admin/attendance")
        )
    ),
    ChurchSectionGroup(
        Res.string.church_group_account, listOf(
            ChurchSection(Res.string.church_profile, Icons.Outlined.AccountCircle, "/mon-profil")
        )
    )
)
