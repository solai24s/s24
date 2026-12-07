package com.example.s24.music

/** An extra button a music app offers, beyond play and skip. */
data class PlayerAction(val id: String, val name: String, val icon: String = "")

private fun pattern(regex: String) = Regex(regex, RegexOption.IGNORE_CASE)

// Android has no standard "like" or "shuffle" button, so apps add their own and only the name
// says which is which. "Dislike" and "thumbs down" must never count as a like.
private val NotLike = pattern("""dis[ _-]?like|thumbs?[ _-]?down""")
private val LikeWords = pattern("""like|thumbs?[ _-]?up|heart|favou?rite|add to (liked|library|collection)|remove from (liked|library|collection)""")
private val LikedWords = pattern("""unlike|remove|undo|liked$""")

/** Icons named like "..._fill" or "..._selected" are the switched-on look. */
private val FilledIcon = pattern("""(^|_)(fill|filled|selected)(_|$)""")

private val PlayerAction.label get() = "$name $id $icon"

fun likeAction(actions: List<PlayerAction>): PlayerAction? =
    actions.firstOrNull { LikeWords.containsMatchIn(it.label) && !NotLike.containsMatchIn(it.label) }

fun shuffleAction(actions: List<PlayerAction>): PlayerAction? =
    actions.firstOrNull { it.label.contains("shuffle", ignoreCase = true) }

/** A like button that offers to undo means the song is already liked. */
fun offersUnlike(action: PlayerAction): Boolean =
    LikedWords.containsMatchIn(action.name) || FilledIcon.containsMatchIn(action.icon)

// Shuffle buttons are named one of two ways. Some say what a tap will do ("Turn shuffle off").
// YouTube Music says how things stand now ("Shuffle off" means it is off), as do its icons
// (shuffle_..._off, and shuffle_..._indicator once on).
private val TapTurnsOff = pattern("""(turn|switch)( the)? shuffle off|turn off shuffle|disable shuffle""")
private val TapTurnsOn = pattern("""(turn|switch)( the)? shuffle on|turn on shuffle|enable shuffle""")
private val SaysOff = pattern("""^shuffle( is)? off$""")
private val SaysOn = pattern("""^shuffle( is)? on$""")
private val OffIcon = pattern("""(^|_)off(_|$)""")
private val OnIcon = pattern("""(^|_)(on|indicator|fill|filled|selected)(_|$)""")

fun shuffleIsOn(action: PlayerAction): Boolean = when {
    TapTurnsOff.containsMatchIn(action.name) -> true
    TapTurnsOn.containsMatchIn(action.name) -> false
    SaysOn.matches(action.name) -> true
    SaysOff.matches(action.name) -> false
    OffIcon.containsMatchIn(action.icon) -> false
    else -> OnIcon.containsMatchIn(action.icon)
}
