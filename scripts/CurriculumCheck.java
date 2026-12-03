package app.startupsteps;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class CurriculumCheck {
    public static void main(String[] args) throws IOException {
        Path root = Path.of(args[0]);
        Curriculum curriculum;
        try (InputStream lessons = Files.newInputStream(root.resolve("curriculum.txt"));
             InputStream examples = Files.newInputStream(root.resolve("detail.txt"))) {
            curriculum = Curriculum.read(lessons, examples);
        }

        require(curriculum.stages.size() == 12, "All 12 stages must ship");
        require(curriculum.lessons.size() >= 100, "The full glossary must ship");
        for (Curriculum.Lesson lesson : curriculum.lessons) {
            require(lesson.reference().startsWith("https://"), "Invalid reference for " + lesson.id);
            for (String prerequisite : lesson.prerequisites) {
                require(curriculum.byId.get(prerequisite).index < lesson.index,
                        "Prerequisite must be reachable before " + lesson.id);
            }
        }
        require(curriculum.search("MVP").get(0).id.equals("mvp"), "MVP alias");
        require(curriculum.search("cAsH-fLoW").get(0).id.equals("cash-flow"), "Punctuation and case");
        require(curriculum.search("customer acquisition COST").get(0).id.equals("cac"), "Multiword full title");
        require(curriculum.search("co-founder").get(0).id.equals("cofounder"), "Hyphenated alternative");
        require(curriculum.search("ladder-raccoon").isEmpty(), "Unknown word has no matches");
        require(curriculum.search(" ").size() == curriculum.lessons.size(), "Blank search shows all lessons");
        require(curriculum.search("").get(0).id.equals("acquisition"), "Blank glossary is alphabetical");

        String heading = "# Stage|Summary|https://example.com\n";
        String broken = heading + "a|Example||b|Meaning|Story|Details|Why|Difference\n";
        requireRejected(broken, "a|Example\n", "Prerequisite");
        String complete = heading + "a|Example|||Meaning|Story|Details|Why|Difference\n";
        requireRejected(complete, "", "second example");
        System.out.printf("Checked %d lessons, %d stages, prerequisites, references, and glossary search.%n",
                curriculum.lessons.size(), curriculum.stages.size());
    }

    private static void requireRejected(String lessons, String examples, String expected) throws IOException {
        try {
            Curriculum.read(input(lessons), input(examples));
            throw new AssertionError("Expected rejection: " + expected);
        } catch (IOException error) {
            require(error.getMessage().contains(expected), "Wrong rejection: " + error.getMessage());
        }
    }

    private static InputStream input(String text) {
        return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
