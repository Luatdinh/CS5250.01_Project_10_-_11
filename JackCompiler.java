import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class JackCompiler {
    public static void main(String[] args) throws Exception {
        if (args.length == 0) {
            printUsage();
            return;
        }

        Mode mode = Mode.COMPILE_VM;
        Path input = null;

        for (String arg : args) {
            switch (arg) {
                case "--xml":
                    mode = Mode.PARSE_XML;
                    break;
                case "--tokens":
                    mode = Mode.TOKENS_XML;
                    break;
                case "--help":
                case "-h":
                    printUsage();
                    return;
                default:
                    if (input != null) {
                        throw new IllegalArgumentException("Only one input path is supported.");
                    }
                    input = Paths.get(arg);
                    break;
            }
        }

        if (input == null) {
            throw new IllegalArgumentException("Missing input path.");
        }

        List<Path> jackFiles = collectJackFiles(input);
        if (jackFiles.isEmpty()) {
            throw new IllegalArgumentException("No .jack files found at: " + input);
        }

        for (Path jackFile : jackFiles) {
            compileOne(jackFile, mode);
        }
    }

    static String escapeXml(String s) {
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }

    private static void printUsage() {
        System.out.println("JackCompiler (split-file variant)");
        System.out.println("Usage:");
        System.out.println("  java JackCompiler <file.jack | directory>");
        System.out.println("  java JackCompiler --xml <file.jack | directory>");
        System.out.println("  java JackCompiler --tokens <file.jack | directory>");
    }

    private static List<Path> collectJackFiles(Path input) throws IOException {
        if (Files.isRegularFile(input)) {
            if (!input.toString().endsWith(".jack")) {
                throw new IllegalArgumentException("Input file must end with .jack: " + input);
            }
            return List.of(input);
        }
        if (!Files.isDirectory(input)) {
            throw new IllegalArgumentException("Input path does not exist: " + input);
        }
        try (Stream<Path> stream = Files.list(input)) {
            return stream
                    .filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".jack"))
                    .sorted()
                    .collect(Collectors.toList());
        }
    }

    private static void compileOne(Path jackFile, Mode mode) throws IOException {
        List<Token> tokens = JackTokenizer.tokenize(jackFile);
        if (tokens.isEmpty()) {
            throw new IllegalArgumentException("No tokens found in " + jackFile);
        }

        switch (mode) {
            case TOKENS_XML:
                writeTokensXml(jackFile, tokens);
                break;
            case PARSE_XML:
                writeTokensXml(jackFile, tokens);
                writeParseXml(jackFile, tokens);
                break;
            case COMPILE_VM:
                writeVm(jackFile, tokens);
                break;
            default:
                throw new IllegalStateException("Unexpected mode: " + mode);
        }
    }

    private static void writeTokensXml(Path jackFile, List<Token> tokens) throws IOException {
        Path output = replaceExtension(jackFile, "T.xml");
        try (XmlWriter xml = new XmlWriter(output)) {
            xml.open("tokens");
            for (Token token : tokens) {
                xml.leaf(token.xmlTag(), escapeXml(token.value));
            }
            xml.close("tokens");
        }
    }

    private static void writeParseXml(Path jackFile, List<Token> tokens) throws IOException {
        Path output = replaceExtension(jackFile, ".xml");
        try (XmlWriter xml = new XmlWriter(output)) {
            XmlCompilationEngine engine = new XmlCompilationEngine(tokens, xml);
            engine.compileClass();
            engine.ensureFullyConsumed();
        }
    }

    private static void writeVm(Path jackFile, List<Token> tokens) throws IOException {
        Path output = replaceExtension(jackFile, ".vm");
        try (VmWriter writer = new VmWriter(output)) {
            VmCompilationEngine engine = new VmCompilationEngine(tokens, writer);
            engine.compileClass();
            engine.ensureFullyConsumed();
        }
    }

    private static Path replaceExtension(Path input, String replacementSuffix) {
        String name = input.getFileName().toString();
        int idx = name.lastIndexOf('.');
        String base = idx >= 0 ? name.substring(0, idx) : name;
        return input.resolveSibling(base + replacementSuffix);
    }
}
