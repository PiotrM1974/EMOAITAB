package pl.emoaitab.app;
public final class TabletToolPolicy {
    private TabletToolPolicy() {}
    public static int percent(int value) {
        if (value < 0 || value > 100) throw new IllegalArgumentException("percent_out_of_range");
        return value;
    }
    public static boolean allowed(String name, boolean greeting) {
        return !greeting && ("get_tablet_status".equals(name) || "capture_front_camera".equals(name)
            || "set_volume".equals(name) || "set_brightness".equals(name) || "start_enrollment".equals(name) || "open_gallery".equals(name) || "start_voice_enrollment".equals(name)
            || java.util.Arrays.asList("inspect_screen", "navigate_tablet", "click_screen_text", "open_accessibility_settings").contains(name)
            || java.util.Arrays.asList("search_youtube", "play_youtube_result", "control_youtube", "close_app", "get_last_route", "show_transit_option", "introduce_yourself", "show_map_photo", "get_place_hours", "get_commute_settings", "get_directions", "find_map_place", "add_note", "list_notes", "add_event", "list_events", "cancel_item", "delete_note", "cancel_event", "get_people", "leave_message", "read_person_messages", "get_my_messages", "take_photo", "list_photos", "show_photo", "show_content", "list_apps", "open_app", "return_to_face").contains(name));
    }
}
