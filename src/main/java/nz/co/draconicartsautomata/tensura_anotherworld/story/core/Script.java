package nz.co.draconicartsautomata.tensura_anotherworld.story.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The whole story as data/&lt;mod&gt;/story/story.json gives it: beats in order, scenes by name, and idle lines. */
public record Script(List<Beat> beats, Map<String, JsonArray> scenes, List<Idle> idle) {
    public static final Script EMPTY = new Script(List.of(), Map.of(), List.of());
    public static final String END = "end";

    /** One thing that counts as reaching a goal. kind: item, advancement, dimension or event. */
    public record Way(String kind, String id) {
        public String key() {
            return kind + " " + id;
        }
    }

    public record Goal(String title, List<Way> any) {
        public boolean met(Set<String> held) {
            return any.stream().anyMatch(w -> held.contains(w.key()));
        }
    }

    /** A step of the story: reach its goals, then talk to who. when: come (they come to you), here (at once, beside you), auto (no meeting). */
    public record Beat(String id, int chapter, String chapterTitle, String title, String who, String when, List<Goal> goals, String journal,
                       String recap, String hint, String hintWho, String hintScene, String give) {
        public boolean met(Set<String> held) {
            return goals.stream().allMatch(g -> g.met(held));
        }
    }

    public record Idle(String who, String from, String until, String flag, String text) {
    }

    public static Script read(JsonObject json) {
        List<Beat> beats = new ArrayList<>();
        for (JsonElement e : json.getAsJsonArray("beats")) {
            JsonObject b = e.getAsJsonObject();
            List<Goal> goals = new ArrayList<>();
            for (JsonElement g : b.getAsJsonArray("goals")) {
                List<Way> any = new ArrayList<>();
                for (JsonElement w : g.getAsJsonObject().getAsJsonArray("any")) {
                    any.add(new Way(text(w.getAsJsonObject(), "kind"), text(w.getAsJsonObject(), "id")));
                }
                goals.add(new Goal(text(g.getAsJsonObject(), "title"), List.copyOf(any)));
            }
            beats.add(new Beat(text(b, "id"), b.get("chapter").getAsInt(), text(b, "chapter_title"), text(b, "title"), text(b, "who"), text(b, "when"),
                    List.copyOf(goals), text(b, "journal"), text(b, "recap"), text(b, "hint"), text(b, "hint_who"), text(b, "hint_scene"), text(b, "give")));
        }
        Map<String, JsonArray> scenes = new LinkedHashMap<>();
        json.getAsJsonObject("scenes").entrySet().forEach(e -> scenes.put(e.getKey(), e.getValue().getAsJsonArray()));
        List<Idle> idle = new ArrayList<>();
        for (JsonElement e : json.getAsJsonArray("idle")) {
            JsonObject i = e.getAsJsonObject();
            idle.add(new Idle(text(i, "who"), text(i, "from"), text(i, "until"), text(i, "if"), text(i, "text")));
        }
        for (Beat b : beats) {
            if (!scenes.containsKey(b.id())) {
                throw new IllegalArgumentException("story: no scene for " + b.id());
            }
        }
        return new Script(List.copyOf(beats), scenes, List.copyOf(idle));
    }

    private static String text(JsonObject o, String key) {
        return o.has(key) ? o.get(key).getAsString() : "";
    }

    /** Where a beat stands in the order; the end lies past the last one, and a name nobody knows is the start. */
    public int index(String id) {
        if (id.equals(END)) {
            return beats.size();
        }
        for (int i = 0; i < beats.size(); i++) {
            if (beats.get(i).id().equals(id)) {
                return i;
            }
        }
        return 0;
    }

    /** What this person can say now, with nothing else to talk about. */
    public List<String> idle(String who, int done, Set<String> flags) {
        return idle.stream().filter(i -> i.who().equals(who) && index(i.from()) < done && (i.until().isEmpty() || done <= index(i.until()))
                && (i.flag().isEmpty() || flags.contains(i.flag()))).map(Idle::text).toList();
    }

    /** The scene as this player hears it: names filled in, and only the lines that fit what they chose before. */
    public static JsonArray tell(JsonArray lines, Set<String> flags, Map<String, String> names) {
        JsonArray out = new JsonArray();
        for (JsonElement e : lines) {
            JsonObject o = e.getAsJsonObject();
            if (o.has("if")) {
                if (flags.contains(o.get("if").getAsString())) {
                    out.addAll(tell(o.getAsJsonArray("lines"), flags, names));
                }
            } else {
                JsonObject copy = o.deepCopy();
                if (copy.has("text")) {
                    copy.addProperty("text", fill(copy.get("text").getAsString(), names));
                }
                if (copy.has("replies")) {
                    for (JsonElement r : copy.getAsJsonArray("replies")) {
                        JsonObject reply = r.getAsJsonObject();
                        reply.addProperty("text", fill(reply.get("text").getAsString(), names));
                        reply.add("lines", tell(reply.getAsJsonArray("lines"), flags, names));
                    }
                }
                out.add(copy);
            }
        }
        return out;
    }

    public static String fill(String text, Map<String, String> names) {
        for (Map.Entry<String, String> n : names.entrySet()) {
            text = text.replace("{" + n.getKey() + "}", n.getValue());
        }
        return text;
    }

    /** What the replies a player picked, in the order they were asked, set in motion: "flag x" and "do x". Null if they don't fit the scene. */
    public static List<String> chosen(JsonArray lines, List<Integer> picks) {
        List<String> out = new ArrayList<>();
        int[] at = {0};
        return walk(lines, picks, at, out) && at[0] == picks.size() ? out : null;
    }

    private static boolean walk(JsonArray lines, List<Integer> picks, int[] at, List<String> out) {
        for (JsonElement e : lines) {
            if (e.getAsJsonObject().has("replies")) {
                JsonArray replies = e.getAsJsonObject().getAsJsonArray("replies");
                if (at[0] >= picks.size()) {
                    return false;
                }
                int pick = picks.get(at[0]++);
                if (pick < 0 || pick >= replies.size()) {
                    return false;
                }
                JsonObject reply = replies.get(pick).getAsJsonObject();
                if (reply.has("flag")) {
                    out.add("flag " + reply.get("flag").getAsString());
                }
                if (reply.has("do")) {
                    out.add("do " + reply.get("do").getAsString());
                }
                if (!walk(reply.getAsJsonArray("lines"), picks, at, out)) {
                    return false;
                }
            }
        }
        return true;
    }
}
