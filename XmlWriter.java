import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class XmlWriter implements AutoCloseable {
    private final BufferedWriter out;
    private int indent = 0;

    XmlWriter(Path path) throws IOException {
        out = Files.newBufferedWriter(path, StandardCharsets.UTF_8);
    }

    void open(String tag) throws IOException {
        writeIndent();
        out.write("<" + tag + ">");
        out.newLine();
        indent++;
    }

    void close(String tag) throws IOException {
        indent--;
        writeIndent();
        out.write("</" + tag + ">");
        out.newLine();
    }

    void leaf(String tag, String value) throws IOException {
        writeIndent();
        out.write("<" + tag + "> " + value + " </" + tag + ">");
        out.newLine();
    }

    private void writeIndent() throws IOException {
        for (int i = 0; i < indent; i++) {
            out.write("  ");
        }
    }

    @Override
    public void close() throws IOException {
        out.close();
    }
}
