package com.example.ui.navigation

object Routes {
    // 5 Main Bottom Nav Destinations
    const val HOME = "home"
    const val LIBRARY = "library"
    const val CREATE = "create"
    const val EXPLORE = "explore"
    const val PROFILE = "profile"

    // Creation & Editors
    const val JOURNAL_EDITOR = "journal_editor/{journalId}"
    fun journalEditor(journalId: Long = 0L) = "journal_editor/$journalId"

    const val JOURNAL_DETAIL = "journal_detail/{journalId}"
    fun journalDetail(journalId: Long) = "journal_detail/$journalId"

    const val PHOTO_UPLOAD = "photo_upload"
    const val VIDEO_UPLOAD = "video_upload"

    const val MEDIA_DETAIL = "media_detail/{mediaId}"
    fun mediaDetail(mediaId: Long) = "media_detail/$mediaId"

    const val WRITING_EDITOR = "writing_editor/{writingType}/{writingId}"
    fun writingEditor(writingType: String, writingId: Long = 0L) =
        "writing_editor/$writingType/$writingId"

    const val ARTICLE_READER = "article_reader/{writingId}"
    fun articleReader(writingId: Long) = "article_reader/$writingId"

    const val COLLECTION_EDITOR = "collection_editor/{collectionId}"
    fun collectionEditor(collectionId: Long = 0L) = "collection_editor/$collectionId"

    const val COLLECTION_DETAIL = "collection_detail/{collectionId}"
    fun collectionDetail(collectionId: Long) = "collection_detail/$collectionId"

    const val SKETCHBOOK = "sketchbook"

    // Library Sub-sections
    const val LIBRARY_SECTION = "library_section/{section}"
    fun librarySection(section: String) = "library_section/$section"

    // Explore Topic Reader
    const val EXPLORE_DETAIL = "explore_detail/{topicId}"
    fun exploreDetail(topicId: String) = "explore_detail/$topicId"

    // Profile, Personalization & Backup
    const val PROFILE_EDIT = "profile_edit"
    const val PERSONALIZATION_SETTINGS = "personalization_settings"
    const val BACKUP_RESTORE = "backup_restore"

    // Book Detail & Interactive Reader
    const val BOOK_DETAIL = "book_detail/{bookKey}"
    fun bookDetail(bookKey: String) = "book_detail/${android.net.Uri.encode(bookKey)}"

    const val BOOK_READER = "book_reader/{bookKey}/{chapterIdx}"
    fun bookReader(bookKey: String, chapterIdx: Int = 0) =
        "book_reader/${android.net.Uri.encode(bookKey)}/$chapterIdx"

    const val PDF_READER = "pdf_reader/{bookKey}?title={title}"
    fun pdfReader(bookKey: String, title: String = "") =
        "pdf_reader/${android.net.Uri.encode(bookKey)}?title=${android.net.Uri.encode(title)}"

    // Productivity & Knowledge Browser
    const val PRODUCTIVITY = "productivity"
    const val BROWSER = "browser?url={url}"
    fun browser(url: String = "") = if (url.isBlank()) "browser?url=" else "browser?url=${android.net.Uri.encode(url)}"

    // Dedicated Spatial Museum Gallery UI Page (Journals, Essays & Notes)
    const val SPATIAL_GALLERY = "spatial_gallery?section={section}"
    fun spatialGallery(section: String = LibrarySections.JOURNAL) = "spatial_gallery?section=$section"

    // Dedicated Lunari Notes Dashboard inside PERSUARI
    const val NOTES_DASHBOARD = "notes_dashboard"

    // Dedicated Lunari Real-Time Voice Call (Gemini Live API)
    const val LUNARI_LIVE_CALL = "lunari_live_call"

    // Theme Studio & Lunari Character Customization
    const val THEME_STUDIO = "theme_studio"
    const val LUNARI_STUDIO = "lunari_studio"

    // School & Learning Ecosystem
    const val SCHOOL_HUB = "school_hub"
    const val SCHOOL_PLANNER = "school_planner"
    const val CORNELL_LIST = "cornell_list?subjectId={subjectId}"
    fun cornellList(subjectId: Long = 0L) = "cornell_list?subjectId=$subjectId"

    const val CORNELL_EDITOR = "cornell_editor/{noteId}?subjectId={subjectId}"
    fun cornellEditor(noteId: Long = 0L, subjectId: Long = 0L) =
        "cornell_editor/$noteId?subjectId=$subjectId"

    const val LEARNING_ARCHIVE = "learning_archive?subjectId={subjectId}"
    fun learningArchive(subjectId: Long = 0L) = "learning_archive?subjectId=$subjectId"
}

object LibrarySections {
    const val PHOTOS = "PHOTOS"
    const val VIDEOS = "VIDEOS"
    const val JOURNAL = "JOURNAL"
    const val ARTICLES = "ARTICLES"
    const val NOTES = "NOTES"
    const val COLLECTIONS = "COLLECTIONS"
    const val BOOKS = "BOOKS"
    const val FILMS = "FILMS"
    const val PLACES = "PLACES"
    const val INTERESTS = "INTERESTS"
    const val SKETCHBOOK = "SKETCHBOOK"
    const val TIMELINE = "TIMELINE"
    const val JOURNEY = "JOURNEY"
    const val FUTURE_SELF = "FUTURE_SELF"
    const val PRODUCTIVITY = "PRODUCTIVITY"
    const val BOOKMARKS = "BOOKMARKS"
}
