package io.ak1.paper

/**
 * Whether the block-based note editor is used. It isn't stable on web yet
 * (freezes on single-threaded JS), so web falls back to the legacy single-body
 * NoteScreen; every other platform uses the block editor.
 */
expect val usesBlockEditor: Boolean
