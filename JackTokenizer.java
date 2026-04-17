import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class JackTokenizer {
    private static final Set<String> KEYWORDS = Set.of(
            "class", "constructor", "function", "method", "field", "static", "var",
            "int", "char", "boolean", "void", "true", "false", "null", "this",
            "let", "do", "if", "else", "while", "return"
    );

    private static final Set<Character> SYMBOLS = new HashSet<>(Arrays.asList(
            '{', '}', '(', ')', '[', ']', '.', ',', ';', '+', '-', '*', '/', '&',
            '|', '<', '>', '=', '~'
    ));

    private JackTokenizer() {
    }

    static List<Token> tokenize(Path input) throws IOException {
        String source = Files.readString(input, StandardCharsets.UTF_8);
        List<Token> tokens = new ArrayList<>();
        int i = 0;
        while (i < source.length()) {
            char c = source.charAt(i);

            if (Character.isWhitespace(c)) {
                i++;
                continue;
            }

            if (c == '/' && i + 1 < source.length()) {
                char n = source.charAt(i + 1);
                if (n == '/') {
                    i += 2;
                    while (i < source.length() && source.charAt(i) != '\n') {
                        i++;
                    }
                    continue;
                }
                if (n == '*') {
                    i += 2;
                    while (i + 1 < source.length() && !(source.charAt(i) == '*' && source.charAt(i + 1) == '/')) {
                        i++;
                    }
                    if (i + 1 >= source.length()) {
                        throw new IllegalArgumentException("Unterminated block comment in " + input);
                    }
                    i += 2;
                    continue;
                }
            }

            if (c == '"') {
                int start = ++i;
                while (i < source.length() && source.charAt(i) != '"') {
                    i++;
                }
                if (i >= source.length()) {
                    throw new IllegalArgumentException("Unterminated string constant in " + input);
                }
                tokens.add(new Token(TokenType.STRING_CONST, source.substring(start, i)));
                i++;
                continue;
            }

            if (SYMBOLS.contains(c)) {
                tokens.add(new Token(TokenType.SYMBOL, String.valueOf(c)));
                i++;
                continue;
            }

            if (Character.isDigit(c)) {
                int start = i;
                while (i < source.length() && Character.isDigit(source.charAt(i))) {
                    i++;
                }
                tokens.add(new Token(TokenType.INT_CONST, source.substring(start, i)));
                continue;
            }

            if (Character.isLetter(c) || c == '_') {
                int start = i;
                while (i < source.length()) {
                    char t = source.charAt(i);
                    if (Character.isLetterOrDigit(t) || t == '_') {
                        i++;
                    } else {
                        break;
                    }
                }
                String word = source.substring(start, i);
                if (KEYWORDS.contains(word)) {
                    tokens.add(new Token(TokenType.KEYWORD, word));
                } else {
                    tokens.add(new Token(TokenType.IDENTIFIER, word));
                }
                continue;
            }

            throw new IllegalArgumentException("Unexpected character '" + c + "' in " + input);
        }
        return tokens;
    }
}
