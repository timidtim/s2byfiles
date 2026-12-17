package com.s2by.files.feature.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime as RAccessTime
import androidx.compose.material.icons.rounded.Add as RAdd
import androidx.compose.material.icons.rounded.AddCircleOutline as RAddCircleOutline
import androidx.compose.material.icons.rounded.AddLink as RAddLink
import androidx.compose.material.icons.rounded.Apps as RApps
import androidx.compose.material.icons.rounded.ArrowDownward as RArrowDownward
import androidx.compose.material.icons.rounded.ArrowDropDown as RArrowDropDown
import androidx.compose.material.icons.rounded.ArrowUpward as RArrowUpward
import androidx.compose.material.icons.rounded.AspectRatio as RAspectRatio
import androidx.compose.material.icons.rounded.Audiotrack as RAudiotrack
import androidx.compose.material.icons.rounded.Block as RBlock
import androidx.compose.material.icons.rounded.Bookmark as RBookmark
import androidx.compose.material.icons.rounded.BookmarkAdd as RBookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkBorder as RBookmarkBorder
import androidx.compose.material.icons.rounded.Bookmarks as RBookmarks
import androidx.compose.material.icons.rounded.BrokenImage as RBrokenImage
import androidx.compose.material.icons.rounded.Build as RBuild
import androidx.compose.material.icons.rounded.CameraAlt as RCameraAlt
import androidx.compose.material.icons.rounded.Category as RCategory
import androidx.compose.material.icons.rounded.Check as RCheck
import androidx.compose.material.icons.rounded.Close as RClose
import androidx.compose.material.icons.rounded.Cloud as RCloud
import androidx.compose.material.icons.rounded.CloudQueue as RCloudQueue
import androidx.compose.material.icons.rounded.Code as RCode
import androidx.compose.material.icons.rounded.Coffee as RCoffee
import androidx.compose.material.icons.rounded.Compare as RCompare
import androidx.compose.material.icons.rounded.ContentCut as RContentCut
import androidx.compose.material.icons.rounded.CopyAll as RCopyAll
import androidx.compose.material.icons.rounded.Crop as RCrop
import androidx.compose.material.icons.rounded.Dashboard as RDashboard
import androidx.compose.material.icons.rounded.DashboardCustomize as RDashboardCustomize
import androidx.compose.material.icons.rounded.DataArray as RDataArray
import androidx.compose.material.icons.rounded.Description as RDescription
import androidx.compose.material.icons.rounded.Difference as RDifference
import androidx.compose.material.icons.rounded.DragHandle as RDragHandle
import androidx.compose.material.icons.rounded.DragIndicator as RDragIndicator
import androidx.compose.material.icons.rounded.DriveFileRenameOutline as RDriveFileRenameOutline
import androidx.compose.material.icons.rounded.East as REast
import androidx.compose.material.icons.rounded.Edit as REdit
import androidx.compose.material.icons.rounded.EditNote as REditNote
import androidx.compose.material.icons.rounded.EditOff as REditOff
import androidx.compose.material.icons.rounded.EnhancedEncryption as REnhancedEncryption
import androidx.compose.material.icons.rounded.Error as RError
import androidx.compose.material.icons.rounded.ErrorOutline as RErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess as RExpandLess
import androidx.compose.material.icons.rounded.ExpandMore as RExpandMore
import androidx.compose.material.icons.rounded.Explore as RExplore
import androidx.compose.material.icons.rounded.Extension as RExtension
import androidx.compose.material.icons.rounded.FileOpen as RFileOpen
import androidx.compose.material.icons.rounded.Flip as RFlip
import androidx.compose.material.icons.rounded.FolderOff as RFolderOff
import androidx.compose.material.icons.rounded.FolderZip as RFolderZip
import androidx.compose.material.icons.rounded.FontDownload as RFontDownload
import androidx.compose.material.icons.rounded.FormatListNumbered as RFormatListNumbered
import androidx.compose.material.icons.rounded.Functions as RFunctions
import androidx.compose.material.icons.rounded.GppBad as RGppBad
import androidx.compose.material.icons.rounded.GppGood as RGppGood
import androidx.compose.material.icons.rounded.GppMaybe as RGppMaybe
import androidx.compose.material.icons.rounded.Gradient as RGradient
import androidx.compose.material.icons.rounded.GridOn as RGridOn
import androidx.compose.material.icons.rounded.Home as RHome
import androidx.compose.material.icons.rounded.Info as RInfo
import androidx.compose.material.icons.rounded.InstallMobile as RInstallMobile
import androidx.compose.material.icons.rounded.KeyboardArrowDown as RKeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp as RKeyboardArrowUp
import androidx.compose.material.icons.rounded.LayersClear as RLayersClear
import androidx.compose.material.icons.rounded.Memory as RMemory
import androidx.compose.material.icons.rounded.Menu as RMenu
import androidx.compose.material.icons.rounded.MoreHoriz as RMoreHoriz
import androidx.compose.material.icons.rounded.MoreVert as RMoreVert
import androidx.compose.material.icons.rounded.Movie as RMovie
import androidx.compose.material.icons.rounded.MusicNote as RMusicNote
import androidx.compose.material.icons.rounded.NorthEast as RNorthEast
import androidx.compose.material.icons.rounded.Outbox as ROutbox
import androidx.compose.material.icons.rounded.Pages as RPages
import androidx.compose.material.icons.rounded.Person as RPerson
import androidx.compose.material.icons.rounded.PictureAsPdf as RPictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow as RPlayArrow
import androidx.compose.material.icons.rounded.Print as RPrint
import androidx.compose.material.icons.rounded.PriorityHigh as RPriorityHigh
import androidx.compose.material.icons.rounded.Public as RPublic
import androidx.compose.material.icons.rounded.PushPin as RPushPin
import androidx.compose.material.icons.rounded.RadioButtonUnchecked as RRadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh as RRefresh
import androidx.compose.material.icons.rounded.RemoveCircleOutline as RRemoveCircleOutline
import androidx.compose.material.icons.rounded.Restore as RRestore
import androidx.compose.material.icons.rounded.RestoreFromTrash as RRestoreFromTrash
import androidx.compose.material.icons.rounded.Save as RSave
import androidx.compose.material.icons.rounded.Search as RSearch
import androidx.compose.material.icons.rounded.SearchOff as RSearchOff
import androidx.compose.material.icons.rounded.Security as RSecurity
import androidx.compose.material.icons.rounded.Settings as RSettings
import androidx.compose.material.icons.rounded.Shuffle as RShuffle
import androidx.compose.material.icons.rounded.SortByAlpha as RSortByAlpha
import androidx.compose.material.icons.rounded.Stop as RStop
import androidx.compose.material.icons.rounded.Storage as RStorage
import androidx.compose.material.icons.rounded.SwapHoriz as RSwapHoriz
import androidx.compose.material.icons.rounded.Tag as RTag
import androidx.compose.material.icons.rounded.Terminal as RTerminal
import androidx.compose.material.icons.rounded.ToggleOn as RToggleOn
import androidx.compose.material.icons.rounded.TouchApp as RTouchApp
import androidx.compose.material.icons.rounded.Translate as RTranslate
import androidx.compose.material.icons.rounded.Tune as RTune
import androidx.compose.material.icons.rounded.Unarchive as RUnarchive
import androidx.compose.material.icons.rounded.VerifiedUser as RVerifiedUser
import androidx.compose.material.icons.rounded.Visibility as RVisibility
import androidx.compose.material.icons.rounded.VisibilityOff as RVisibilityOff
import androidx.compose.material.icons.rounded.WbSunny as RWbSunny
import androidx.compose.material.icons.rounded.West as RWest
import androidx.compose.material.icons.rounded.Wifi as RWifi
import androidx.compose.material.icons.rounded.WifiOff as RWifiOff
import androidx.compose.material.icons.automirrored.rounded.ArrowBack as AutoArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward as AutoArrowForward
import androidx.compose.material.icons.automirrored.rounded.Article as AutoArticle
import androidx.compose.material.icons.automirrored.rounded.CallMerge as AutoCallMerge
import androidx.compose.material.icons.automirrored.rounded.CallSplit as AutoCallSplit
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove as AutoDriveFileMove
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile as AutoInsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft as AutoKeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight as AutoKeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.List as AutoList
import androidx.compose.material.icons.automirrored.rounded.ManageSearch as AutoManageSearch
import androidx.compose.material.icons.automirrored.rounded.NoteAdd as AutoNoteAdd
import androidx.compose.material.icons.automirrored.rounded.OpenInNew as AutoOpenInNew
import androidx.compose.material.icons.automirrored.rounded.Redo as AutoRedo
import androidx.compose.material.icons.automirrored.rounded.TextSnippet as AutoTextSnippet
import androidx.compose.material.icons.automirrored.rounded.Undo as AutoUndo
import androidx.compose.material.icons.automirrored.rounded.ViewList as AutoViewList
import androidx.compose.material.icons.automirrored.rounded.ViewQuilt as AutoViewQuilt
import androidx.compose.ui.graphics.vector.ImageVector

/** Icons used around the app (toolbars, menus, lists, dialogs) that can be restyled in Settings, Icons. */
internal val UI_ICONS: List<Pair<String, ImageVector>> = listOf(
    "Access time" to Icons.Rounded.RAccessTime,
    "Add" to Icons.Rounded.RAdd,
    "Add circle outline" to Icons.Rounded.RAddCircleOutline,
    "Add link" to Icons.Rounded.RAddLink,
    "Apps" to Icons.Rounded.RApps,
    "Arrow downward" to Icons.Rounded.RArrowDownward,
    "Arrow drop down" to Icons.Rounded.RArrowDropDown,
    "Arrow upward" to Icons.Rounded.RArrowUpward,
    "Aspect ratio" to Icons.Rounded.RAspectRatio,
    "Audiotrack" to Icons.Rounded.RAudiotrack,
    "Block" to Icons.Rounded.RBlock,
    "Bookmark" to Icons.Rounded.RBookmark,
    "Bookmark add" to Icons.Rounded.RBookmarkAdd,
    "Bookmark border" to Icons.Rounded.RBookmarkBorder,
    "Bookmarks" to Icons.Rounded.RBookmarks,
    "Broken image" to Icons.Rounded.RBrokenImage,
    "Build" to Icons.Rounded.RBuild,
    "Camera alt" to Icons.Rounded.RCameraAlt,
    "Category" to Icons.Rounded.RCategory,
    "Check" to Icons.Rounded.RCheck,
    "Close" to Icons.Rounded.RClose,
    "Cloud" to Icons.Rounded.RCloud,
    "Cloud queue" to Icons.Rounded.RCloudQueue,
    "Code" to Icons.Rounded.RCode,
    "Coffee" to Icons.Rounded.RCoffee,
    "Compare" to Icons.Rounded.RCompare,
    "Content cut" to Icons.Rounded.RContentCut,
    "Copy all" to Icons.Rounded.RCopyAll,
    "Crop" to Icons.Rounded.RCrop,
    "Dashboard" to Icons.Rounded.RDashboard,
    "Dashboard customize" to Icons.Rounded.RDashboardCustomize,
    "Data array" to Icons.Rounded.RDataArray,
    "Description" to Icons.Rounded.RDescription,
    "Difference" to Icons.Rounded.RDifference,
    "Drag handle" to Icons.Rounded.RDragHandle,
    "Drag indicator" to Icons.Rounded.RDragIndicator,
    "Drive file rename outline" to Icons.Rounded.RDriveFileRenameOutline,
    "East" to Icons.Rounded.REast,
    "Edit" to Icons.Rounded.REdit,
    "Edit note" to Icons.Rounded.REditNote,
    "Edit off" to Icons.Rounded.REditOff,
    "Enhanced encryption" to Icons.Rounded.REnhancedEncryption,
    "Error" to Icons.Rounded.RError,
    "Error outline" to Icons.Rounded.RErrorOutline,
    "Expand less" to Icons.Rounded.RExpandLess,
    "Expand more" to Icons.Rounded.RExpandMore,
    "Explore" to Icons.Rounded.RExplore,
    "Extension" to Icons.Rounded.RExtension,
    "File open" to Icons.Rounded.RFileOpen,
    "Flip" to Icons.Rounded.RFlip,
    "Folder off" to Icons.Rounded.RFolderOff,
    "Folder zip" to Icons.Rounded.RFolderZip,
    "Font download" to Icons.Rounded.RFontDownload,
    "Format list numbered" to Icons.Rounded.RFormatListNumbered,
    "Functions" to Icons.Rounded.RFunctions,
    "Gpp bad" to Icons.Rounded.RGppBad,
    "Gpp good" to Icons.Rounded.RGppGood,
    "Gpp maybe" to Icons.Rounded.RGppMaybe,
    "Gradient" to Icons.Rounded.RGradient,
    "Grid on" to Icons.Rounded.RGridOn,
    "Home" to Icons.Rounded.RHome,
    "Info" to Icons.Rounded.RInfo,
    "Install mobile" to Icons.Rounded.RInstallMobile,
    "Keyboard arrow down" to Icons.Rounded.RKeyboardArrowDown,
    "Keyboard arrow up" to Icons.Rounded.RKeyboardArrowUp,
    "Layers clear" to Icons.Rounded.RLayersClear,
    "Memory" to Icons.Rounded.RMemory,
    "Menu" to Icons.Rounded.RMenu,
    "More horiz" to Icons.Rounded.RMoreHoriz,
    "More vert" to Icons.Rounded.RMoreVert,
    "Movie" to Icons.Rounded.RMovie,
    "Music note" to Icons.Rounded.RMusicNote,
    "North east" to Icons.Rounded.RNorthEast,
    "Outbox" to Icons.Rounded.ROutbox,
    "Pages" to Icons.Rounded.RPages,
    "Person" to Icons.Rounded.RPerson,
    "Picture as pdf" to Icons.Rounded.RPictureAsPdf,
    "Play arrow" to Icons.Rounded.RPlayArrow,
    "Print" to Icons.Rounded.RPrint,
    "Priority high" to Icons.Rounded.RPriorityHigh,
    "Public" to Icons.Rounded.RPublic,
    "Push pin" to Icons.Rounded.RPushPin,
    "Radio button unchecked" to Icons.Rounded.RRadioButtonUnchecked,
    "Refresh" to Icons.Rounded.RRefresh,
    "Remove circle outline" to Icons.Rounded.RRemoveCircleOutline,
    "Restore" to Icons.Rounded.RRestore,
    "Restore from trash" to Icons.Rounded.RRestoreFromTrash,
    "Save" to Icons.Rounded.RSave,
    "Search" to Icons.Rounded.RSearch,
    "Search off" to Icons.Rounded.RSearchOff,
    "Security" to Icons.Rounded.RSecurity,
    "Settings" to Icons.Rounded.RSettings,
    "Shuffle" to Icons.Rounded.RShuffle,
    "Sort by alpha" to Icons.Rounded.RSortByAlpha,
    "Stop" to Icons.Rounded.RStop,
    "Storage" to Icons.Rounded.RStorage,
    "Swap horiz" to Icons.Rounded.RSwapHoriz,
    "Tag" to Icons.Rounded.RTag,
    "Terminal" to Icons.Rounded.RTerminal,
    "Toggle on" to Icons.Rounded.RToggleOn,
    "Touch app" to Icons.Rounded.RTouchApp,
    "Translate" to Icons.Rounded.RTranslate,
    "Tune" to Icons.Rounded.RTune,
    "Unarchive" to Icons.Rounded.RUnarchive,
    "Verified user" to Icons.Rounded.RVerifiedUser,
    "Visibility" to Icons.Rounded.RVisibility,
    "Visibility off" to Icons.Rounded.RVisibilityOff,
    "Wb sunny" to Icons.Rounded.RWbSunny,
    "West" to Icons.Rounded.RWest,
    "Wifi" to Icons.Rounded.RWifi,
    "Wifi off" to Icons.Rounded.RWifiOff,
    "Arrow back" to Icons.AutoMirrored.Rounded.AutoArrowBack,
    "Arrow forward" to Icons.AutoMirrored.Rounded.AutoArrowForward,
    "Article" to Icons.AutoMirrored.Rounded.AutoArticle,
    "Call merge" to Icons.AutoMirrored.Rounded.AutoCallMerge,
    "Call split" to Icons.AutoMirrored.Rounded.AutoCallSplit,
    "Drive file move" to Icons.AutoMirrored.Rounded.AutoDriveFileMove,
    "Insert drive file" to Icons.AutoMirrored.Rounded.AutoInsertDriveFile,
    "Keyboard arrow left" to Icons.AutoMirrored.Rounded.AutoKeyboardArrowLeft,
    "Keyboard arrow right" to Icons.AutoMirrored.Rounded.AutoKeyboardArrowRight,
    "List" to Icons.AutoMirrored.Rounded.AutoList,
    "Manage search" to Icons.AutoMirrored.Rounded.AutoManageSearch,
    "Note add" to Icons.AutoMirrored.Rounded.AutoNoteAdd,
    "Open in new" to Icons.AutoMirrored.Rounded.AutoOpenInNew,
    "Redo" to Icons.AutoMirrored.Rounded.AutoRedo,
    "Text snippet" to Icons.AutoMirrored.Rounded.AutoTextSnippet,
    "Undo" to Icons.AutoMirrored.Rounded.AutoUndo,
    "View list" to Icons.AutoMirrored.Rounded.AutoViewList,
    "View quilt" to Icons.AutoMirrored.Rounded.AutoViewQuilt,
)
