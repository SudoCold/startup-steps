package app.startupsteps;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class Curriculum {
    final List<Stage> stages = new ArrayList<>();
    final List<Lesson> lessons = new ArrayList<>();
    final Map<String, Lesson> byId = new LinkedHashMap<>();
    final Map<String, String> examples = new LinkedHashMap<>();

    static Curriculum read(InputStream input, InputStream exampleInput) throws IOException {
        Curriculum result = new Curriculum();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            Stage stage = null;
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                String[] fields = line.split("\\|", -1);
                if (line.startsWith("# ") && fields.length == 3) {
                    stage = new Stage(result.stages.size() + 1, fields[0].substring(2), fields[1], fields[2]);
                    result.stages.add(stage);
                    continue;
                }
                if (stage == null || fields.length != 9 || result.byId.containsKey(fields[0])
                        || !fields[0].matches("[a-z0-9]+(?:-[a-z0-9]+)*")
                        || fields[1].trim().isEmpty()
                        || Arrays.stream(fields).skip(4).anyMatch(field -> field.trim().isEmpty())) {
                    throw new IOException("Invalid curriculum entry: " + fields[0]);
                }
                Lesson lesson = new Lesson(fields, stage, result.lessons.size());
                for (String prerequisite : lesson.prerequisites) {
                    if (!result.byId.containsKey(prerequisite)) {
                        throw new IOException("Prerequisite must precede " + lesson.id + ": " + prerequisite);
                    }
                }
                stage.lessons.add(lesson);
                result.lessons.add(lesson);
                result.byId.put(lesson.id, lesson);
            }
        }
        if (result.lessons.isEmpty()) throw new IOException("Empty curriculum");
        for (Stage stage : result.stages) {
            if (stage.lessons.isEmpty()) throw new IOException("Empty stage: " + stage.title);
        }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(exampleInput, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                String[] parts = line.split("\\|", 2);
                if (parts.length != 2 || !result.byId.containsKey(parts[0]) || parts[1].trim().isEmpty()
                        || result.examples.putIfAbsent(parts[0], parts[1].replace(" ~ ", "\n\n")) != null) {
                    throw new IOException("Invalid additional example: " + parts[0]);
                }
            }
        }
        if (result.examples.size() != result.lessons.size()) throw new IOException("A lesson is missing its second example");
        return result;
    }

    List<Lesson> search(String query) {
        String normalized = normalize(query);
        List<Lesson> result = new ArrayList<>();
        for (Lesson lesson : lessons) {
            String title = normalize(lesson.title);
            String searchable = title + " " + normalize(lesson.aliases);
            if (Arrays.stream(normalized.split(" ")).allMatch(searchable::contains)) result.add(lesson);
        }
        result.sort((a, b) -> {
            int rank = Integer.compare(rank(a, normalized), rank(b, normalized));
            return rank == 0 ? a.title.compareToIgnoreCase(b.title) : rank;
        });
        return result;
    }

    private static int rank(Lesson lesson, String query) {
        if (query.isEmpty()) return 0;
        String title = normalize(lesson.title);
        if (title.equals(query)) return 0;
        if (Arrays.asList(normalize(lesson.aliases).split(" ")).contains(query)) return 1;
        return title.startsWith(query) ? 2 : 3;
    }

    private static String normalize(String value) {
        return value.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
    }

    static final class Stage {
        final int number;
        final String title;
        final String summary;
        final String source;
        final List<Lesson> lessons = new ArrayList<>();

        Stage(int number, String title, String summary, String source) {
            this.number = number;
            this.title = title;
            this.summary = summary;
            this.source = source;
        }
    }

    static final class Lesson {
        final Stage stage;
        final int index;
        final String id;
        final String title;
        final String aliases;
        final List<String> prerequisites;
        final String definition;
        final String story;
        final String explanation;
        final String impact;
        final String distinction;

        String reference() {
            switch (id) {
                case "vesting":
                case "cliff":
                    return "https://carta.com/learn/equity/stock-options/vesting/";
                case "cap-table":
                    return "https://carta.com/learn/startups/equity-management/cap-table/";
                case "hiring":
                case "company-culture":
                    return "https://www.sba.gov/business-guide/manage-your-business/hire-manage-employees";
                case "contract":
                case "nda":
                    return "https://www.wipo.int/en/web/trade-secrets";
                case "equity":
                case "valuation":
                case "pre-money":
                case "post-money":
                case "funding-round":
                case "venture-capital":
                    return "https://www.sec.gov/resources-small-businesses/glossary";
                case "acquisition":
                case "exit":
                    return "https://www.sec.gov/resources-small-businesses/capital-raising-building-blocks/exit-strategies-liquidity";
                case "scalability":
                case "economies-of-scale":
                case "network-effects":
                case "moat":
                case "defensibility":
                case "expansion":
                    return "https://www.ycombinator.com/library/4D-yc-s-essential-startup-advice";
                default:
                    return stage.source;
            }
        }

        Lesson(String[] fields, Stage stage, int index) {
            this.stage = stage;
            this.index = index;
            id = fields[0];
            title = fields[1];
            aliases = fields[2];
            prerequisites = fields[3].isEmpty() ? new ArrayList<>() : Arrays.asList(fields[3].split(","));
            definition = fields[4];
            story = fields[5];
            explanation = fields[6];
            impact = fields[7];
            distinction = fields[8];
        }
    }
}
