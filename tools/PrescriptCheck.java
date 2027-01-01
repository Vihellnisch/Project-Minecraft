import com.slop.projectminecraft.index.Prescript;
import com.slop.projectminecraft.index.Prescript.Step;
import com.slop.projectminecraft.index.PrescriptGrammar;
import com.slop.projectminecraft.index.PrescriptGrammar.Ctx;
import com.slop.projectminecraft.index.PrescriptHints;
import java.util.*;
import java.util.stream.*;

/**
 * Writes 10,000 Prescripts and tries them, without the game: javac them with this into a folder, then java PrescriptCheck [seed] [samples].
 * Each is carried out by somebody who does exactly what it asks (it must be obeyed in time), by somebody who does nothing (it must fail),
 * and by somebody who does what it forbids (it must fail at once); its facts must be possible together; its English is checked for
 * leftovers and slips; and repeats are counted.
 */
public class PrescriptCheck {
    static final Map<String, Integer> BAD = new TreeMap<>();
    static final Map<String, String> EXAMPLE = new HashMap<>();

    static void bad(String why, Prescript p) {
        BAD.merge(why, 1, Integer::sum);
        EXAMPLE.putIfAbsent(why, p.text.replace("\n", " // ") + "   " + p.steps + " forbid=" + p.forbid);
    }

    /** What being so also makes so (written apart from the grammar's own rules, to catch them out). */
    static Set<String> facts(Step s) {
        Set<String> f = new HashSet<>(s.conds());
        f.remove("unbroken");
        if (s.act().equals("keep") || s.act().equals("go")) f.add(s.target());
        if (f.contains("wave45")) f.addAll(List.of("waving", "look:sky45"));
        if (f.contains("waveup")) f.addAll(List.of("waving", "look:up"));
        if (f.contains("wavedown")) f.addAll(List.of("waving", "look:down"));
        if (f.contains("water")) f.add("wet");
        if (f.contains("midnight")) f.add("night");
        if (s.act().equals("greet") || s.act().equals("bow")) f.add("sneaking");
        if (s.target().equals("swim")) f.addAll(List.of("water", "wet"));
        if (s.target().equals("crouched")) f.add("sneaking");
        if (s.target().equals("sprint")) f.add("sprint");
        if (s.act().equals("loose")) f.add("look:up");
        return f;
    }

    static final List<Set<String>> NEVER = Stream.of("look:up look:down look:sky45 look:sun", "look:north look:south look:east look:west", "dawn noon dusk", "noon night", "dawn midnight", "dusk midnight",
            "empty held:flower held:stick held:bone held:feather held:fish held:dirt held:torch", "on:grass on:sand on:road on:planks on:stone", "roof sky", "underground sky", "underground look:sun",
            "underground look:moon", "roof look:sun", "noon look:moon", "midnight look:sun", "night look:sun", "rain look:sun", "rain look:moon", "sprint sneaking").map(x -> Set.of(x.split(" "))).toList();

    static boolean impossible(Set<String> f) {
        for (Set<String> n : NEVER) if (n.stream().filter(f::contains).count() > 1) return true;
        return false;
    }

    static Prescript copy(Prescript p) {
        Prescript q = new Prescript(p.id, p.kind, p.text, p.steps, p.forbid, p.limit, p.grace, p.cruel, p.forged, p.atonement);
        q.who = p.who;
        return q;
    }

    static void check(Prescript p) {
        if (p.kind == Prescript.Kind.UNREADABLE) {
            if (!p.steps.isEmpty()) bad("unreadable with steps", p);
            return;
        }
        // obeyed by somebody who does just that
        Prescript q = copy(p);
        for (Step s : p.steps) {
            Set<String> f = facts(s);
            if (impossible(f)) bad("impossible together", p);
            int at = q.at;
            for (int i = 0; i < 1300 && q.open() && q.at == at; i++) {
                if (!s.act().equals("keep") && !s.act().equals("go")) q.offer(s.act(), Set.of(s.target()), s.act().equals("walk") ? 0.2 : s.act().equals("fall") || s.act().equals("push") ? s.n() + 0.5 : 1, f);
                if (q.open() && q.at == at) q.tick(f);
            }
        }
        if (q.state != Prescript.State.OBEYED) bad("doing it does not finish it: " + q.state, p);
        // not by somebody who does nothing
        q = copy(p);
        for (int i = 0; i < p.limit + 2 && q.open(); i++) q.tick(Set.of());
        if (q.state != Prescript.State.FAILED) bad("doing nothing does not fail it", p);
        // nor by doing what it forbids
        if (!p.forbid.isEmpty()) {
            q = copy(p);
            q.offer(p.forbid, Set.of(), 1, Set.of());
            if (q.open()) q.tick(Set.of(p.forbid));
            if (q.state != Prescript.State.FAILED) bad("the ban does nothing", p);
        }
        // (a condition left out: it must not count)
        for (Step s : p.steps) if (!s.conds().isEmpty() && !s.conds().equals(List.of("unbroken")) && !s.act().equals("keep") && !s.act().equals("go")) {
            q = new Prescript(1, p.kind, "", List.of(s), "", 1200, 1, false, false, false);
            if (q.offer(s.act(), Set.of(s.target()), 99, Set.of())) bad("counts without its condition", p);
        }
        boolean clock = p.steps.stream().anyMatch(s -> s.act().equals("sleep") || s.target().equals("look:moon") || s.conds().stream().anyMatch(Set.of("dawn", "noon", "dusk", "night", "midnight")::contains));
        if (clock && p.limit < 24000) bad("the hour may not come round in time", p);
        for (Step s : p.steps) if (s.conds().contains("alone") && (s.toString().contains("villager") || s.act().equals("give") || s.act().equals("trade"))) bad("alone with somebody", p);
        if (p.limit < 1200 || p.limit > 72000) bad("limit", p);
        int secs = p.steps.stream().mapToInt(s -> s.act().equals("keep") ? s.n() : s.act().equals("walk") ? s.n() / 2 : 2).sum();
        if (secs * 20 * 1.3 > p.limit) bad("no time for it", p);
    }

    static void english(Prescript p) {
        String t = p.text;
        for (String x : new String[]{"{", "}", "|", "  ", " ,", " .", "..", ",.", "-1", " - ", "null", "one times", "a an ", " a a ", "one cow", ", ,", ",,", "\" ."}) if (t.contains(x)) bad("text has '" + x + "'", p);
        for (String s : t.split("(?<=[.:?!]\"?)\\s+")) {
            if (s.isEmpty()) continue;
            if (!Character.isUpperCase(s.charAt(0)) && s.charAt(0) != '"') bad("sentence without a capital", p);
            if (!s.matches("(?s).*[.:\"]$")) bad("sentence without an end", p);
        }
        if (java.util.regex.Pattern.compile("\\b(\\w+) \\1\\b", 2).matcher(t.replace("had had", "")).find()) bad("a word twice", p);
        if (java.util.regex.Pattern.compile("\\ba [aeiou]", 2).matcher(t.replaceAll("(?i)\\ba (one|un|eu)", "x")).find()) bad("a before a vowel", p);
        if (java.util.regex.Pattern.compile("\\ban [^aeiouh]", 2).matcher(t).find()) bad("an before a consonant", p);
    }

    public static void main(String[] a) {
        long seed = a.length > 0 ? Long.parseLong(a[0]) : 1;
        int samples = a.length > 1 ? Integer.parseInt(a[1]) : 0;
        Random r = new Random(seed);
        Ctx full = new Ctx(true, true, true, true, true, PrescriptGrammar.ANYTHING, "Steve");
        if (samples > 0) {
            for (int i = 1; i <= samples; i++) {
                Prescript p = PrescriptGrammar.write(r, full);
                System.out.println(i + "\t" + p.kind + "\t" + PrescriptGrammar.limitWords(p.limit) + "\t" + p.text.replace("\n", " ") + "\t" + PrescriptGrammar.plain(p) + "\t" + p.cruel);
            }
            return;
        }
        Map<String, Integer> kinds = new TreeMap<>(), texts = new HashMap<>(), acts = new TreeMap<>(), limits = new TreeMap<>(), counts = new TreeMap<>();
        Set<String> pieces = new HashSet<>();
        int cruel = 0, friends = 0;
        Set<String> silent = new TreeSet<>();
        for (int i = 0; i < 10000; i++) {
            Ctx c = i % 5 == 0 ? new Ctx(false, false, false, false, false, i / 5 % 3, "") : full;
            Prescript p = i % 40 < 3 && i % 2 == 0 && i % 80 >= 40 || i % 40 == 1 ? PrescriptGrammar.write(r, c, Prescript.Kind.PLAIN, 0, true, false) : i % 40 == 2 ? PrescriptGrammar.write(r, c, Prescript.Kind.PLAIN, 0, false, true) : PrescriptGrammar.write(r, c);
            check(p);
            english(p);
            if (c != full && (p.text.contains("your own") || p.steps.toString().contains("player") || !p.who.isEmpty() || p.steps.toString().contains("friend") || p.steps.toString().contains("fr_") || p.steps.toString().contains("rain"))) bad("asks for what they haven't got", p);
            if (p.text.contains("Steve") && p.who.isEmpty()) bad("names somebody it isn't about", p);
            if (p.says.size() != p.steps.size()) bad("a step without its words", p);
            if (!p.who.isEmpty()) friends++;
            for (Prescript.Kind k : List.of(p.kind)) for (Step s : p.steps) {
                if (PrescriptGrammar.plain(p, s).isEmpty()) bad("a step with no plain words", p);
                if (PrescriptHints.counts(s).isEmpty() && !s.conds().isEmpty()) silent.add(s.act() + ":" + s.target() + " " + s.conds());
                String h = PrescriptHints.counts(s) + PrescriptHints.amiss(s, Set.of());
                if (h.contains("{") || h.contains("null")) bad("a hint with a hole in it", p);
            }
            if (c.cruelty() == 0 && p.cruel) bad("cruel where it may not be", p);
            kinds.merge(p.kind + "", 1, Integer::sum);
            texts.merge(p.text, 1, Integer::sum);
            limits.merge(PrescriptGrammar.limitWords(p.limit), 1, Integer::sum);
            counts.merge(p.steps.size() + " steps", 1, Integer::sum);
            for (Step s : p.steps) {
                acts.merge(s.act(), 1, Integer::sum);
                pieces.add(s.act() + ":" + s.target());
            }
            if (p.cruel) cruel++;
        }
        System.out.println("kinds " + kinds + "\nsteps " + counts + "\nlimits " + limits + "\nacts " + acts.size() + " " + acts + "\nacts x things used " + pieces.size() + ", cruel " + cruel + ", about a friend " + friends + " (of 8000 with one there)\nhints with nothing to say about a condition " + silent);
        System.out.println("different texts " + texts.size() + " of 10000; most repeated " + texts.entrySet().stream().max(Map.Entry.comparingByValue()).get());
        int all = PrescriptGrammar.asked().entrySet().stream().filter(e -> !e.getKey().equals("cond") && !e.getKey().equals("forbid")).mapToInt(e -> e.getValue().size()).sum();
        System.out.println("things it can ask " + all);
        if (BAD.isEmpty()) System.out.println("ALL GOOD");
        BAD.forEach((k, v) -> System.out.println("BAD " + v + " x " + k + "\n    " + EXAMPLE.get(k)));
    }
}
