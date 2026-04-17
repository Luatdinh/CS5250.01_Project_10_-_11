public final class Token {
    final TokenType type;
    final String value;

    Token(TokenType type, String value) {
        this.type = type;
        this.value = value;
    }

    String xmlTag() {
        switch (type) {
            case KEYWORD: return "keyword";
            case SYMBOL: return "symbol";
            case IDENTIFIER: return "identifier";
            case INT_CONST: return "integerConstant";
            case STRING_CONST: return "stringConstant";
            default: throw new IllegalStateException("Unexpected type: " + type);
        }
    }

    @Override
    public String toString() {
        return type + ":" + value;
    }
}
