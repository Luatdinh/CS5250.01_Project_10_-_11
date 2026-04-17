import java.io.IOException;
import java.util.List;
import java.util.Set;

public final class VmCompilationEngine {
    private static final Set<String> OP_SET = Set.of("+", "-", "*", "/", "&", "|", "<", ">", "=");
    private static final Set<String> KEYWORD_CONSTANTS = Set.of("true", "false", "null", "this");

    private final TokenStream in;
    private final VmWriter vm;
    private final SymbolTable symbols = new SymbolTable();

    private String className;
    private int labelCounter = 0;

    VmCompilationEngine(List<Token> tokens, VmWriter vm) {
        this.in = new TokenStream(tokens);
        this.vm = vm;
    }

    void ensureFullyConsumed() {
        in.ensureFullyConsumed();
    }

    void compileClass() throws IOException {
        in.expectValue("class");
        className = in.expectType(TokenType.IDENTIFIER).value;
        in.expectValue("{");

        while (in.peekValue("static") || in.peekValue("field")) {
            compileClassVarDec();
        }

        while (in.peekValue("constructor") || in.peekValue("function") || in.peekValue("method")) {
            compileSubroutine();
        }

        in.expectValue("}");
    }

    private void compileClassVarDec() {
        Kind kind = in.peekValue("static") ? Kind.STATIC : Kind.FIELD;
        in.advance();
        String type = compileTypeName();
        String name = in.expectType(TokenType.IDENTIFIER).value;
        symbols.define(name, type, kind);
        while (in.peekValue(",")) {
            in.advance();
            name = in.expectType(TokenType.IDENTIFIER).value;
            symbols.define(name, type, kind);
        }
        in.expectValue(";");
    }

    private String compileTypeName() {
        Token token = in.advance();
        if (token.type == TokenType.IDENTIFIER ||
                token.value.equals("int") || token.value.equals("char") || token.value.equals("boolean")) {
            return token.value;
        }
        throw new IllegalArgumentException("Expected type but found " + token);
    }

    private void compileSubroutine() throws IOException {
        String subroutineType = in.advance().value;
        in.advance();
        String subroutineName = in.expectType(TokenType.IDENTIFIER).value;

        symbols.startSubroutine();
        if (subroutineType.equals("method")) {
            symbols.define("this", className, Kind.ARG);
        }

        in.expectValue("(");
        compileParameterList();
        in.expectValue(")");

        in.expectValue("{");
        while (in.peekValue("var")) {
            compileVarDec();
        }

        int localCount = symbols.varCount(Kind.VAR);
        vm.writeFunction(className + "." + subroutineName, localCount);

        if (subroutineType.equals("constructor")) {
            vm.writePush("constant", symbols.varCount(Kind.FIELD));
            vm.writeCall("Memory.alloc", 1);
            vm.writePop("pointer", 0);
        } else if (subroutineType.equals("method")) {
            vm.writePush("argument", 0);
            vm.writePop("pointer", 0);
        }

        compileStatements();
        in.expectValue("}");
    }

    private void compileParameterList() {
        if (!in.peekValue(")")) {
            String type = compileTypeName();
            String name = in.expectType(TokenType.IDENTIFIER).value;
            symbols.define(name, type, Kind.ARG);
            while (in.peekValue(",")) {
                in.advance();
                type = compileTypeName();
                name = in.expectType(TokenType.IDENTIFIER).value;
                symbols.define(name, type, Kind.ARG);
            }
        }
    }

    private void compileVarDec() {
        in.expectValue("var");
        String type = compileTypeName();
        String name = in.expectType(TokenType.IDENTIFIER).value;
        symbols.define(name, type, Kind.VAR);
        while (in.peekValue(",")) {
            in.advance();
            name = in.expectType(TokenType.IDENTIFIER).value;
            symbols.define(name, type, Kind.VAR);
        }
        in.expectValue(";");
    }

    private void compileStatements() throws IOException {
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
    }

    private void compileLet() throws IOException {
        in.expectValue("let");
        String name = in.expectType(TokenType.IDENTIFIER).value;
        boolean isArray = false;

        if (in.peekValue("[")) {
            isArray = true;
            pushVariable(name);
            in.advance();
            compileExpression();
            in.expectValue("]");
            vm.writeArithmetic("add");
        }

        in.expectValue("=");
        compileExpression();
        in.expectValue(";");

        if (isArray) {
            vm.writePop("temp", 0);
            vm.writePop("pointer", 1);
            vm.writePush("temp", 0);
            vm.writePop("that", 0);
        } else {
            popVariable(name);
        }
    }

    private void compileIf() throws IOException {
        in.expectValue("if");
        String trueLabel = newLabel("IF_TRUE");
        String falseLabel = newLabel("IF_FALSE");
        String endLabel = newLabel("IF_END");

        in.expectValue("(");
        compileExpression();
        in.expectValue(")");

        vm.writeIf(trueLabel);
        vm.writeGoto(falseLabel);
        vm.writeLabel(trueLabel);

        in.expectValue("{");
        compileStatements();
        in.expectValue("}");

        if (in.peekValue("else")) {
            vm.writeGoto(endLabel);
            vm.writeLabel(falseLabel);
            in.advance();
            in.expectValue("{");
            compileStatements();
            in.expectValue("}");
            vm.writeLabel(endLabel);
        } else {
            vm.writeLabel(falseLabel);
        }
    }

    private void compileWhile() throws IOException {
        in.expectValue("while");
        String expLabel = newLabel("WHILE_EXP");
        String endLabel = newLabel("WHILE_END");

        vm.writeLabel(expLabel);
        in.expectValue("(");
        compileExpression();
        in.expectValue(")");
        vm.writeArithmetic("not");
        vm.writeIf(endLabel);

        in.expectValue("{");
        compileStatements();
        in.expectValue("}");

        vm.writeGoto(expLabel);
        vm.writeLabel(endLabel);
    }

    private void compileDo() throws IOException {
        in.expectValue("do");
        compileSubroutineCall();
        in.expectValue(";");
        vm.writePop("temp", 0);
    }

    private void compileReturn() throws IOException {
        in.expectValue("return");
        if (!in.peekValue(";")) {
            compileExpression();
        } else {
            vm.writePush("constant", 0);
        }
        in.expectValue(";");
        vm.writeReturn();
    }

    private void compileExpression() throws IOException {
        compileTerm();
        while (in.peek() != null && OP_SET.contains(in.peek().value)) {
            String op = in.advance().value;
            compileTerm();
            writeBinaryOp(op);
        }
    }

    private void compileTerm() throws IOException {
        Token token = in.peek();
        if (token == null) {
            throw new IllegalArgumentException("Unexpected end of term.");
        }

        switch (token.type) {
            case INT_CONST:
                in.advance();
                vm.writePush("constant", Integer.parseInt(token.value));
                return;
            case STRING_CONST:
                in.advance();
                writeStringConstant(token.value);
                return;
            case KEYWORD:
                if (!KEYWORD_CONSTANTS.contains(token.value)) {
                    break;
                }
                in.advance();
                writeKeywordConstant(token.value);
                return;
            case IDENTIFIER:
                Token next = in.peek(1);
                if (next != null && next.value.equals("[")) {
                    String name = in.advance().value;
                    pushVariable(name);
                    in.advance();
                    compileExpression();
                    in.expectValue("]");
                    vm.writeArithmetic("add");
                    vm.writePop("pointer", 1);
                    vm.writePush("that", 0);
                    return;
                }
                if (next != null && (next.value.equals("(") || next.value.equals("."))) {
                    compileSubroutineCall();
                    return;
                }
                String name = in.advance().value;
                pushVariable(name);
                return;
            default:
                break;
        }

        if (token.value.equals("(")) {
            in.advance();
            compileExpression();
            in.expectValue(")");
            return;
        }

        if (Set.of("-", "~").contains(token.value)) {
            String op = in.advance().value;
            compileTerm();
            if (op.equals("-")) {
                vm.writeArithmetic("neg");
            } else {
                vm.writeArithmetic("not");
            }
            return;
        }

        throw new IllegalArgumentException("Unexpected token in term: " + token);
    }

    private int compileExpressionList() throws IOException {
        int count = 0;
        if (!in.peekValue(")")) {
            compileExpression();
            count++;
            while (in.peekValue(",")) {
                in.advance();
                compileExpression();
                count++;
            }
        }
        return count;
    }

    private void compileSubroutineCall() throws IOException {
        String first = in.expectType(TokenType.IDENTIFIER).value;
        int nArgs = 0;
        String callName;

        if (in.peekValue(".")) {
            in.advance();
            String second = in.expectType(TokenType.IDENTIFIER).value;
            Kind kind = symbols.kindOf(first);
            if (kind != Kind.NONE) {
                pushVariable(first);
                nArgs = 1;
                callName = symbols.typeOf(first) + "." + second;
            } else {
                callName = first + "." + second;
            }
        } else {
            vm.writePush("pointer", 0);
            nArgs = 1;
            callName = className + "." + first;
        }

        in.expectValue("(");
        nArgs += compileExpressionList();
        in.expectValue(")");
        vm.writeCall(callName, nArgs);
    }

    private void writeBinaryOp(String op) throws IOException {
        switch (op) {
            case "+": vm.writeArithmetic("add"); break;
            case "-": vm.writeArithmetic("sub"); break;
            case "*": vm.writeCall("Math.multiply", 2); break;
            case "/": vm.writeCall("Math.divide", 2); break;
            case "&": vm.writeArithmetic("and"); break;
            case "|": vm.writeArithmetic("or"); break;
            case "<": vm.writeArithmetic("lt"); break;
            case ">": vm.writeArithmetic("gt"); break;
            case "=": vm.writeArithmetic("eq"); break;
            default: throw new IllegalArgumentException("Unknown operator: " + op);
        }
    }

    private void writeKeywordConstant(String keyword) throws IOException {
        switch (keyword) {
            case "true":
                vm.writePush("constant", 0);
                vm.writeArithmetic("not");
                break;
            case "false":
            case "null":
                vm.writePush("constant", 0);
                break;
            case "this":
                vm.writePush("pointer", 0);
                break;
            default:
                throw new IllegalArgumentException("Unknown keyword constant: " + keyword);
        }
    }

    private void writeStringConstant(String s) throws IOException {
        vm.writePush("constant", s.length());
        vm.writeCall("String.new", 1);
        for (int i = 0; i < s.length(); i++) {
            vm.writePush("constant", s.charAt(i));
            vm.writeCall("String.appendChar", 2);
        }
    }

    private void pushVariable(String name) throws IOException {
        Kind kind = symbols.kindOf(name);
        int index = symbols.indexOf(name);
        if (kind == Kind.NONE || index < 0) {
            throw new IllegalArgumentException("Undefined variable: " + name);
        }
        vm.writePush(segmentOf(kind), index);
    }

    private void popVariable(String name) throws IOException {
        Kind kind = symbols.kindOf(name);
        int index = symbols.indexOf(name);
        if (kind == Kind.NONE || index < 0) {
            throw new IllegalArgumentException("Undefined variable: " + name);
        }
        vm.writePop(segmentOf(kind), index);
    }

    private String segmentOf(Kind kind) {
        switch (kind) {
            case STATIC: return "static";
            case FIELD: return "this";
            case ARG: return "argument";
            case VAR: return "local";
            default: throw new IllegalArgumentException("Unexpected kind: " + kind);
        }
    }

    private String newLabel(String prefix) {
        return className + "$" + prefix + labelCounter++;
    }
}
