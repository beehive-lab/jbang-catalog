//JAVA 25
//FILES starter/pom.xml
//FILES starter/src/main/java/FirstGpu.java
// SPDX-License-Identifier: Apache-2.0
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class Starter {
    public static void main(String[] args) throws IOException {
        if (args.length > 1 || (args.length == 1 && args[0].startsWith("-"))) {
            System.out.println("Usage: jbang starter@beehive-lab [new-project-directory]");
            if (args.length != 1 || !args[0].equals("--help")) {
                System.exit(2);
            }
            return;
        }
        Path project = Path.of(args.length == 1 ? args[0] : "tornado-starter");
        if (Files.exists(project)) {
            System.err.println("Choose a new directory. " + project + " already exists.");
            System.exit(1);
        }
        Files.createDirectory(project);
        for (String file : List.of("pom.xml", "src/main/java/FirstGpu.java")) {
            try (var source = Starter.class.getResourceAsStream("/" + Path.of(file).getFileName())) {
                if (source == null) {
                    throw new IOException("Missing starter resource " + file);
                }
                Path destination = project.resolve(file);
                Files.createDirectories(destination.getParent());
                Files.copy(source, destination);
            }
        }
        Files.writeString(project.resolve(".gitignore"), "/target/\n");
        System.out.println("Created " + project + ". Inside that directory, run with JDK 25 and Maven:");
        System.out.println("mvn -q compile exec:exec");
    }
}
