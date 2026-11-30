package app.slate.notes.widgets

import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

// The receivers Android talks to about each kind of widget: it names them in the widget picker
// (see AndroidManifest.xml and res/xml/widget_*.xml) and tells them when widgets are placed,
// updated and removed. Glance does the drawing; these only say which widget is which. Keeping
// widgets up to date while the app is closed is the background check's job (background/FolderCheck.kt).

/** The note widget's receiver. */
class NoteWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NoteWidget()
}

/** The list widget's receiver. */
class ChecklistWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ChecklistWidget()
}

/** The reminders widget's receiver. */
class RemindersWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RemindersWidget()
}

/** The New note and New list widget's receiver. It shows nothing from the folder, so it needs no refreshing. */
class NewNoteWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NewNoteWidget()
}
