import java.util.HashMap;
import java.util.Map;

public final class SymbolTable {
    private final Map<String, Symbol> classScope = new HashMap<>();
    private final Map<String, Symbol> subroutineScope = new HashMap<>();
    private final Map<Kind, Integer> counters = new HashMap<>();

    SymbolTable() {
        counters.put(Kind.STATIC, 0);
        counters.put(Kind.FIELD, 0);
        counters.put(Kind.ARG, 0);
        counters.put(Kind.VAR, 0);
    }

    void startSubroutine() {
        subroutineScope.clear();
        counters.put(Kind.ARG, 0);
        counters.put(Kind.VAR, 0);
    }

    void define(String name, String type, Kind kind) {
        int index = counters.get(kind);
        counters.put(kind, index + 1);
        Symbol symbol = new Symbol(type, kind, index);
        if (kind == Kind.STATIC || kind == Kind.FIELD) {
            classScope.put(name, symbol);
        } else if (kind == Kind.ARG || kind == Kind.VAR) {
            subroutineScope.put(name, symbol);
        } else {
            throw new IllegalArgumentException("Cannot define symbol with kind NONE");
        }
    }

    int varCount(Kind kind) {
        return counters.get(kind);
    }

    Kind kindOf(String name) {
        Symbol s = resolve(name);
        return s == null ? Kind.NONE : s.kind;
    }

    String typeOf(String name) {
        Symbol s = resolve(name);
        return s == null ? null : s.type;
    }

    int indexOf(String name) {
        Symbol s = resolve(name);
        return s == null ? -1 : s.index;
    }

    private Symbol resolve(String name) {
        Symbol s = subroutineScope.get(name);
        if (s != null) {
            return s;
        }
        return classScope.get(name);
    }

    private static final class Symbol {
        final String type;
        final Kind kind;
        final int index;

        Symbol(String type, Kind kind, int index) {
            this.type = type;
            this.kind = kind;
            this.index = index;
        }
    }
}
