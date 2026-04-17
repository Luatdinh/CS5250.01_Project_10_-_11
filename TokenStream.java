import java.util.List;

public final class TokenStream {
    private final List<Token> tokens;
    private int index = 0;

    TokenStream(List<Token> tokens) {
        this.tokens = tokens;
    }

    boolean hasMore() {
        return index < tokens.size();
    }

    Token peek() {
        return peek(0);
    }

    Token peek(int offset) {
        int pos = index + offset;
        if (pos >= tokens.size()) {
            return null;
        }
        return tokens.get(pos);
    }

    Token advance() {
        Token token = peek();
        if (token == null) {
            throw new IllegalStateException("Unexpected end of token stream.");
        }
        index++;
        return token;
    }

    boolean peekValue(String value) {
        Token token = peek();
        return token != null && token.value.equals(value);
    }

    boolean peekType(TokenType type) {
        Token token = peek();
        return token != null && token.type == type;
    }

    Token expectValue(String value) {
        Token token = advance();
        if (!token.value.equals(value)) {
            throw new IllegalArgumentException("Expected '" + value + "' but found " + token);
        }
        return token;
    }

    Token expectType(TokenType type) {
        Token token = advance();
        if (token.type != type) {
            throw new IllegalArgumentException("Expected " + type + " but found " + token);
        }
        return token;
    }

    void ensureFullyConsumed() {
        if (hasMore()) {
            throw new IllegalArgumentException("Unexpected extra token: " + peek());
        }
    }
}
