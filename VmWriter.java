import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class VmWriter implements AutoCloseable {
    private final BufferedWriter out;

    VmWriter(Path path) throws IOException {
        out = Files.newBufferedWriter(path, StandardCharsets.UTF_8);
    }

    void writePush(String segment, int index) throws IOException {
        writeLine("push " + segment + " " + index);
    }

    void writePop(String segment, int index) throws IOException {
        writeLine("pop " + segment + " " + index);
    }

    void writeArithmetic(String command) throws IOException {
        writeLine(command);
    }

    void writeLabel(String label) throws IOException {
        writeLine("label " + label);
    }

    void writeGoto(String label) throws IOException {
        writeLine("goto " + label);
    }

    void writeIf(String label) throws IOException {
        writeLine("if-goto " + label);
    }

    void writeCall(String name, int nArgs) throws IOException {
        writeLine("call " + name + " " + nArgs);
    }

    void writeFunction(String name, int nLocals) throws IOException {
        writeLine("function " + name + " " + nLocals);
    }

    void writeReturn() throws IOException {
        writeLine("return");
    }

    private void writeLine(String line) throws IOException {
        out.write(line);
        out.newLine();
    }

    @Override
    public void close() throws IOException {
        out.close();
    }
}
