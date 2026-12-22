# Changelog

What's new in each release of Notes. The newest is at the top.

## 0.2.5

- Notes now needs Android 16 or later. On older versions, the one you have keeps working but gets no more updates.

## 0.2.4

Look
- Colours now match your phone's Settings app: pages are a shade deeper, so cards stand out from them.
- Search bars are white in light mode, like the one in Settings. Dark mode keeps its search bar as before.

## 0.2.3

Syncing
- When a note is changed on two devices before they sync, Syncthing's copy of the other version no longer shows up as a separate note. The note gets a "Sync conflict" label, and opening it lets you see the other version and keep this one, use the other, or keep both. The version you don't keep goes to the trash.
- Notes now keep up while the app is closed: reminders added on another device ring, and widgets update a few seconds after a change syncs in on the phone's storage, or within half an hour on other storage.
- Settings shows when Notes last checked the folder in the background.
- Opening the app is quicker with a big folder, because only notes that changed are read again.
- Uses less battery while open when the notes are on the phone's own storage.

## 0.2.2

Widgets
- The widget picker now shows a preview of each widget, in your wallpaper colours.

## 0.2.1

Widgets
- A List widget puts a checklist on your home screen, and you can tick items off right there.
- A Note widget shows a note in its colour; tap it to open the note.
- A Reminders widget lists your next reminders, soonest first.
- A New note widget has New note and New list buttons.
- List and Note widgets ask which note to show when you add them, and keep showing it when you rename it, move it to another notebook or rename its notebook. Notes changed on another device show up in widgets within about half an hour, or straight away when you open the app.

Shortcuts
- Long-press the app icon for New note and New list.

## 0.2.0

Notebooks
- Notes now live in notebooks, set out the same way as Folio, the GNOME notes app, so you can sync one folder and use your notes in both.
- Notes that weren't in a notebook are moved into a new Unsorted notebook, along with their pictures.
- Make, rename, recolour and delete notebooks; notebook colours are shared with Folio.
- Notebook chips across the top of Notes and Lists show one notebook at a time, and new notes go into the one you're viewing.
- Move notes to another notebook from a note's menu, by tapping the notebook under its title, or several at once after a long press.
- Deleted notes, and deleted notebooks, go to the same trash Folio uses, and come back to their notebook when restored.

Tabs
- Three tabs: Notes, Lists (just your checklists, where + makes a new list straight away) and Organize (notebooks, reminders and the trash).

Removed
- Labels and archiving, which Folio doesn't have. Archived notes are back in your lists, and any labels already in your files are left untouched.

Look and fixes
- The + button now sits in the same place as in Contacts and Twill, and cards line up with the screen edges the same way.

## 0.1.0

- Notes are plain Markdown (.md) files in a folder you choose; no account and no cloud. A welcome screen walks you through picking it.
- A pinned welcome note with an example of every kind of formatting, added the first time you open a folder.
- Notes show as a grid of cards (or a list), with pinned notes at the top, as in Google Keep.
- Checklists: tick items off, add items with Enter, indent them, and keep ticked items folded away at the bottom. Turn any note into a checklist and back.
- Colours, labels, pins, archive and reminders, kept inside each note's file so they travel with it.
- Pictures from your gallery, saved next to the note and shown across its top.
- Pick several notes with a long press to pin, colour, label, archive or delete them together.
- Browse: reminders, archive, trash, every label and your folders in one place.
- Deleted notes wait in the trash for 7 days, and can be put back. Undo after deleting or archiving.
- Notes save themselves as you type, and update on screen when their file changes on another device or in another app. If a note changes elsewhere while you're editing it, you choose which version to keep.
- A formatted view with headings, lists, tickable checkboxes, quotes, code, pictures and links.
- Search across titles, text and labels, archived notes included.
