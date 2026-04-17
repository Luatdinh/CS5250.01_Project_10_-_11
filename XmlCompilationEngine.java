import java.io.IOException;
import java.util.List;
import java.util.Set;

public final class XmlCompilationEngine {
    private static final Set<String> OP_SET = Set.of("+", "-", "*", "/", "&", "|", "<", ">", "=");
    private static final Set<String> UNARY_OP_SET = Set.of("-", "~");
    private static final Set<String> KEYWORD_CONSTANTS = Set.of("true", "false", "null", "this");

    private final TokenStream in;
    private final XmlWriter xml;

    XmlCompilationEngine(List<Token> tokens, XmlWriter xml) {
        this.in = new TokenStream(tokens);
        this.xml = xml;
    }

    void ensureFullyConsumed() {
        in.ensureFullyConsumed();
    }

    void compileClass() throws IOException {
        xml.open("class");
        writeToken(in.expectValue("class"));
        writeToken(in.expectType(TokenType.IDENTIFIER));
        writeToken(in.expectValue("{"));

        while (in.peekValue("static") || in.peekValue("field")) {
            compileClassVarDec();
        }

        while (in.peekValue("constructor") || in.peekValue("function") || in.peekValue("method")) {
            compileSubroutine();
        }

        writeToken(in.expectValue("}"));
        xml.close("class");
    }

    private void compileClassVarDec() throws IOException {
        xml.open("classVarDec");
        writeToken(in.advance());
        compileType();
        writeToken(in.expectType(TokenType.IDENTIFIER));
        while (in.peekValue(",")) {
            writeToken(in.advance());
            writeToken(in.expectType(TokenType.IDENTIFIER));
        }
        writeToken(in.expectValue(";"));
        xml.close("classVarDec");
    }

    private void compileType() throws IOException {
        if (in.peekType(TokenType.IDENTIFIER) ||
                in.peekValue("int") || in.peekValue("char") || in.peekValue("boolean")) {
            writeToken(in.advance());
        } else {
            throw new IllegalArgumentException("Expected type but found " + in.peek());
        }
    }

    private void compileSubroutine() throws IOException {
        xml.open("subroutineDec");
        writeToken(in.advance());
        if (in.peekValue("void")) {
            writeToken(in.advance());
        } else {
            compileType();
        }
        writeToken(in.expectType(TokenType.IDENTIFIER));
        writeToken(in.expectValue("("));
        compileParameterList();
        writeToken(in.expectValue(")"));
        compileSubroutineBody();
        xml.close("subroutineDec");
    }

    private void compileParameterList() throws IOException {
        xml.open("parameterList");
        if (!in.peekValue(")")) {
            compileType();
            writeToken(in.expectType(TokenType.IDENTIFIER));
            while (in.peekValue(",")) {
                writeToken(in.advance());
                compileType();
                writeToken(in.expectType(TokenType.IDENTIFIER));
            }
        }
        xml.close("parameterList");
    }

    private void compileSubroutineBody() throws IOException {
        xml.open("subroutineBody");
        writeToken(in.expectValue("{"));
        while (in.peekValue("var")) {
            compileVarDec();
        }
        compileStatements();
        writeToken(in.expectValue("}"));
        xml.close("subroutineBody");
    }

    private void compileVarDec() throws IOException {
        xml.open("varDec");
        writeToken(in.expectValue("var"));
        compileType();
        writeToken(in.expectType(TokenType.IDENTIFIER));
        while (in.peekValue(",")) {
            writeToken(in.advance());
            writeToken(in.expectType(TokenType.IDENTIFIER));
        }
        writeToken(in.expectValue(";"));
        xml.close("varDec");
    }

    private void compileStatements() throws IOException {
        xml.open("statements");
        while (true) {
            if (in.peekValue("let")) {
                compileLet();
            } else if (in.peekValue("if")) {
                compileIf();
            } else if (in.peekValue("while")) {
                compileWhile();
            } else if (in.peekValue("do")) {
                compileDo();
            } else if (in.peekValue("return")) {
                compileReturn();
            } else {
                break;
            }
        }
        xml.close("statements");
    }

    private void compileLet() throws IOException {
        xml.open("letStatement");
        writeToken(in.expectValue("let"));
        writeToken(in.expectType(TokenType.IDENTIFIER));
        if (in.peekValue("[")) {
            writeToken(in.advance());
            compileExpression();
            writeToken(in.expectValue("]"));
        }
        writeToken(in.expectValue("="));
        compileExpression();
        writeToken(in.expectValue(";"));
        xml.close("letStatement");
    }

    private void compileIf() throws IOException {
        xml.open("ifStatement");
        writeToken(in.expectValue("if"));
        writeToken(in.expectValue("("));
        compileExpression();
        writeToken(in.expectValue(")"));
        writeToken(in.expectValue("{"));
        compileStatements();
        writeToken(in.expectValue("}"));
        if (in.peekValue("else")) {
            writeToken(in.advance());
            writeToken(in.expectValue("{"));
            compileStatements();
            writeToken(in.expectValue("}"));
        }
        xml.close("ifStatement");
    }

    private void compileWhile() throws IOException {
        xml.open("whileStatement");
        writeToken(in.expectValue("while"));
        writeToken(in.expectValue("("));
        compileExpression();
        writeToken(in.expectValue(")"));
        writeToken(in.expectValue("{"));
        compileStatements();
        writeToken(in.expectValue("}"));
        xml.close("whileStatement");
    }

    private void compileDo() throws IOException {
        xml.open("doStatement");
        writeToken(in.expectValue("do"));
        compileSubroutineCall();
        writeToken(in.expectValue(";"));
        xml.close("doStatement");
    }

    private void compileReturn() throws IOException {
        xml.open("returnStatement");
        writeToken(in.expectValue("return"));
        if (!in.peekValue(";")) {
            compileExpression();
        }
        writeToken(in.expectValue(";"));
        xml.close("returnStatement");
    }

    private void compileExpression() throws IOException {
        xml.open("expression");
        compileTerm();
        while (in.peek() != null && OP_SET.contains(in.peek().value)) {
            writeToken(in.advance());
            compileTerm();
        }
        xml.close("expression");
    }

    private void compileTerm() throws IOException {
        xml.open("term");
        Token token = in.peek();
        if (token == null) {
            throw new IllegalArgumentException("Unexpected end of term.");
        }

        if (token.type == TokenType.INT_CONST || token.type == TokenType.STRING_CONST ||
                (token.type == TokenType.KEYWORD && KEYWORD_CONSTANTS.contains(token.value))) {
            writeToken(in.advance());
        } else if (token.value.equals("(")) {
            writeToken(in.advance());
            compileExpression();
            writeToken(in.expectValue(")"));
        } else if (UNARY_OP_SET.contains(token.value)) {
            writeToken(in.advance());
            compileTerm();
        } else if (token.type == TokenType.IDENTIFIER) {
            Token next = in.peek(1);
            if (next != null && next.value.equals("[")) {
                writeToken(in.advance());
                writeToken(in.advance());
                compileExpression();
                writeToken(in.expectValue("]"));
            } else if (next != null && (next.value.equals("(") || next.value.equals("."))) {
                compileSubroutineCall();
            } else {
                writeToken(in.advance());
            }
        } else {
            throw new IllegalArgumentException("Unexpected token in term: " + token);
        }
        xml.close("term");
    }

    private void compileSubroutineCall() throws IOException {
        writeToken(in.expectType(TokenType.IDENTIFIER));
        if (in.peekValue(".")) {
            writeToken(in.advance());
            writeToken(in.expectType(TokenType.IDENTIFIER));
        }
        writeToken(in.expectValue("("));
        compileExpressionList();
        writeToken(in.expectValue(")"));
    }

    private void compileExpressionList() throws IOException {
        xml.open("expressionList");
        if (!in.peekValue(")")) {
            compileExpression();
            while (in.peekValue(",")) {
                writeToken(in.advance());
                compileExpression();
            }
        }
        xml.close("expressionList");
    }

    private void writeToken(Token token) throws IOException {
        xml.leaf(token.xmlTag(), JackCompiler.escapeXml(token.value));
    }
}
