#include <cctype>
#include <cmath>
#include <fstream>
#include <iostream>
#include <map>
#include <sstream>
#include <stdexcept>
#include <string>
#include <utility>
#include <vector>

struct Value {
    enum Kind { Integer, Floating, Boolean, Text };
    Kind kind;
    long long integer = 0;
    double floating = 0.0;
    bool boolean = false;
    std::string text;

    Value() : kind(Integer) {}
    Value(long long value) : kind(Integer), integer(value) {}
    Value(double value) : kind(Floating), floating(value) {}
    Value(bool value) : kind(Boolean), boolean(value) {}
    Value(const char* value) : kind(Text), text(value) {}
    Value(const std::string& value) : kind(Text), text(value) {}
};

enum class TokenType {
    Eof, Int, Float, Bool, Char, String, Id, Number, FloatNumber,
    StringLit, CharLit, True, False, If, Else, While, For, Print, Return, Void,
    Plus, Minus, Star, Slash, Percent, Assign, Equal, NotEqual,
    Less, LessEqual, Greater, GreaterEqual, And, Or, Not,
    LParen, RParen, LBrace, RBrace, LBracket, RBracket, Semicolon, Comma
};

struct Token {
    TokenType type;
    std::string text;
};

class Lexer {
    const std::string& source;
    size_t pos = 0;
    int line = 1;
    int column = 1;

    void advance() {
        if (pos < source.size()) {
            if (source[pos] == '\n') { ++line; column = 1; }
            else { ++column; }
            ++pos;
        }
    }

public:
    explicit Lexer(const std::string& text) : source(text) {}
    std::vector<Token> scan() {
        std::vector<Token> tokens;
        while (pos < source.size()) {
            char c = source[pos];
            if (std::isspace(static_cast<unsigned char>(c))) { advance(); continue; }
            if (c == '/' && pos + 1 < source.size() && source[pos + 1] == '/') {
                while (pos < source.size() && source[pos] != '\n') advance();
                continue;
            }
            if (c == '/' && pos + 1 < source.size() && source[pos + 1] == '*') {
                advance(); advance();
                while (pos < source.size() && !(source[pos] == '*' && pos + 1 < source.size() && source[pos + 1] == '/')) advance();
                if (pos < source.size()) { advance(); advance(); }
                continue;
            }
            if (std::isalpha(static_cast<unsigned char>(c)) || c == '_') {
                size_t start = pos;
                while (pos < source.size() && (std::isalnum(static_cast<unsigned char>(source[pos])) || source[pos] == '_')) advance();
                std::string word = source.substr(start, pos - start);
                if (word == "int") tokens.push_back({TokenType::Int, word});
                else if (word == "float") tokens.push_back({TokenType::Float, word});
                else if (word == "bool") tokens.push_back({TokenType::Bool, word});
                else if (word == "char") tokens.push_back({TokenType::Char, word});
                else if (word == "string") tokens.push_back({TokenType::String, word});
                else if (word == "true") tokens.push_back({TokenType::True, word});
                else if (word == "false") tokens.push_back({TokenType::False, word});
                else if (word == "if") tokens.push_back({TokenType::If, word});
                else if (word == "else") tokens.push_back({TokenType::Else, word});
                else if (word == "while") tokens.push_back({TokenType::While, word});
                else if (word == "for") tokens.push_back({TokenType::For, word});
                else if (word == "print") tokens.push_back({TokenType::Print, word});
                else if (word == "return") tokens.push_back({TokenType::Return, word});
                else if (word == "void") tokens.push_back({TokenType::Void, word});
                else tokens.push_back({TokenType::Id, word});
                continue;
            }
            if (std::isdigit(static_cast<unsigned char>(c))) {
                size_t start = pos;
                while (pos < source.size() && std::isdigit(static_cast<unsigned char>(source[pos]))) advance();
                if (pos < source.size() && source[pos] == '.') {
                    advance();
                    while (pos < source.size() && std::isdigit(static_cast<unsigned char>(source[pos]))) advance();
                    tokens.push_back({TokenType::FloatNumber, source.substr(start, pos - start)});
                } else tokens.push_back({TokenType::Number, source.substr(start, pos - start)});
                continue;
            }
            if (c == '"' || c == '\'') {
                char quote = c;
                advance();
                std::string text;
                while (pos < source.size() && source[pos] != quote) {
                    if (source[pos] == '\\' && pos + 1 < source.size()) {
                        advance();
                        char escaped = source[pos];
                        if (escaped == 'n') text += '\n';
                        else if (escaped == 't') text += '\t';
                        else text += escaped;
                        advance();
                    } else { text += source[pos]; advance(); }
                }
                if (pos >= source.size()) throw std::runtime_error("unterminated string or character literal");
                advance();
                tokens.push_back({quote == '"' ? TokenType::StringLit : TokenType::CharLit, text});
                continue;
            }
            auto two = [&](const char* text, TokenType type) {
                if (pos + 1 < source.size() && source[pos] == text[0] && source[pos + 1] == text[1]) {
                    std::string value{text[0], text[1]};
                    advance(); advance(); tokens.push_back({type, value}); return true;
                }
                return false;
            };
            if (two("==", TokenType::Equal) || two("!=", TokenType::NotEqual) ||
                two("<=", TokenType::LessEqual) || two(">=", TokenType::GreaterEqual) ||
                two("&&", TokenType::And) || two("||", TokenType::Or)) continue;
            switch (c) {
                case '+': advance(); tokens.push_back({TokenType::Plus, "+"}); break;
                case '-': advance(); tokens.push_back({TokenType::Minus, "-"}); break;
                case '*': advance(); tokens.push_back({TokenType::Star, "*"}); break;
                case '/': advance(); tokens.push_back({TokenType::Slash, "/"}); break;
                case '%': advance(); tokens.push_back({TokenType::Percent, "%"}); break;
                case '=': advance(); tokens.push_back({TokenType::Assign, "="}); break;
                case '<': advance(); tokens.push_back({TokenType::Less, "<"}); break;
                case '>': advance(); tokens.push_back({TokenType::Greater, ">"}); break;
                case '!': advance(); tokens.push_back({TokenType::Not, "!"}); break;
                case '(': advance(); tokens.push_back({TokenType::LParen, "("}); break;
                case ')': advance(); tokens.push_back({TokenType::RParen, ")"}); break;
                case '{': advance(); tokens.push_back({TokenType::LBrace, "{"}); break;
                case '}': advance(); tokens.push_back({TokenType::RBrace, "}"}); break;
                case '[': advance(); tokens.push_back({TokenType::LBracket, "["}); break;
                case ']': advance(); tokens.push_back({TokenType::RBracket, "]"}); break;
                case ';': advance(); tokens.push_back({TokenType::Semicolon, ";"}); break;
                case ',': advance(); tokens.push_back({TokenType::Comma, ","}); break;
                default: throw std::runtime_error(std::string("unexpected character: ") + c);
            }
        }
        tokens.push_back({TokenType::Eof, ""});
        return tokens;
    }
};

struct Environment {
    std::map<std::string, Value> values;
};

class Parser {
    std::vector<Token> tokens;
    size_t pos = 0;
    Environment env;

    Token& current() { return tokens[pos]; }
    bool match(TokenType type) { if (current().type == type) { ++pos; return true; } return false; }
    Token expect(TokenType type, const std::string& message) {
        if (current().type != type) throw std::runtime_error(message);
        return tokens[pos++];
    }

    long double number(const Value& value) {
        if (value.kind == Value::Integer) return value.integer;
        if (value.kind == Value::Floating) return value.floating;
        throw std::runtime_error("numeric value expected");
    }
    bool truth(const Value& value) {
        if (value.kind == Value::Boolean) return value.boolean;
        if (value.kind == Value::Integer) return value.integer != 0;
        if (value.kind == Value::Floating) return value.floating != 0.0;
        if (value.kind == Value::Text) return !value.text.empty();
        return false;
    }
    Value expression();

    void printValue(const Value& value) {
        if (value.kind == Value::Integer) std::cout << value.integer;
        else if (value.kind == Value::Floating) std::cout << value.floating;
        else if (value.kind == Value::Boolean) std::cout << (value.boolean ? "true" : "false");
        else std::cout << value.text;
        std::cout << '\n';
    }

    Value primary() {
        if (match(TokenType::Number)) return (long long)std::stoll(tokens[pos - 1].text);
        if (match(TokenType::FloatNumber)) return std::stod(tokens[pos - 1].text);
        if (match(TokenType::StringLit)) return tokens[pos - 1].text;
        if (match(TokenType::CharLit)) return tokens[pos - 1].text;
        if (match(TokenType::True)) return true;
        if (match(TokenType::False)) return false;
        if (match(TokenType::Id)) {
            std::string name = tokens[pos - 1].text;
            auto it = env.values.find(name);
            if (it == env.values.end()) throw std::runtime_error("undefined variable: " + name);
            return it->second;
        }
        if (match(TokenType::LParen)) { Value v = expression(); expect(TokenType::RParen, "')' expected"); return v; }
        throw std::runtime_error("expression expected");
    }
    Value unary() {
        if (match(TokenType::Not)) return !truth(unary());
        if (match(TokenType::Minus)) return -number(unary());
        if (match(TokenType::Plus)) return number(unary());
        return primary();
    }
    Value multiplicative() {
        Value left = unary();
        while (current().type == TokenType::Star || current().type == TokenType::Slash || current().type == TokenType::Percent) {
            Token op = tokens[pos++]; Value right = unary();
            long double a = number(left), b = number(right);
            if (b == 0) throw std::runtime_error("division by zero");
            if (op.type == TokenType::Star) left = (a == std::floor(a) && b == std::floor(b)) ? Value((long long)(a * b)) : Value((double)(a * b));
            else if (op.type == TokenType::Slash) left = (a == std::floor(a) && b == std::floor(b)) ? Value((long long)(a / b)) : Value((double)(a / b));
            else left = (long long)a % (long long)b;
        }
        return left;
    }
    Value additive() {
        Value left = multiplicative();
        while (current().type == TokenType::Plus || current().type == TokenType::Minus) {
            Token op = tokens[pos++]; Value right = multiplicative();
            if (op.type == TokenType::Plus && (left.kind == Value::Text || right.kind == Value::Text)) {
                std::ostringstream out;
                if (left.kind == Value::Text) out << left.text; else out << number(left);
                if (right.kind == Value::Text) out << right.text; else out << number(right);
                left = out.str();
            } else {
                long double a = number(left), b = number(right);
                left = (a == std::floor(a) && b == std::floor(b)) ? Value((long long)((op.type == TokenType::Plus) ? a + b : a - b)) : Value((double)((op.type == TokenType::Plus) ? a + b : a - b));
            }
        }
        return left;
    }
    Value relational() {
        Value left = additive();
        while (current().type == TokenType::Less || current().type == TokenType::LessEqual ||
               current().type == TokenType::Greater || current().type == TokenType::GreaterEqual ||
               current().type == TokenType::Equal || current().type == TokenType::NotEqual) {
            Token op = tokens[pos++]; Value right = additive();
            long double a = number(left), b = number(right);
            if (op.type == TokenType::Less) left = a < b;
            else if (op.type == TokenType::LessEqual) left = a <= b;
            else if (op.type == TokenType::Greater) left = a > b;
            else if (op.type == TokenType::GreaterEqual) left = a >= b;
            else if (op.type == TokenType::Equal) left = a == b;
            else left = a != b;
        }
        return left;
    }
    Value logicalAnd() {
        Value left = relational();
        while (match(TokenType::And)) left = truth(left) && truth(relational());
        return left;
    }
    Value logicalOr() {
        Value left = logicalAnd();
        while (match(TokenType::Or)) left = truth(left) || truth(logicalAnd());
        return left;
    }

    void block();
    void statement();

public:
    explicit Parser(std::vector<Token> input) : tokens(std::move(input)) {}
    void run() { while (current().type != TokenType::Eof) statement(); }
};

Value Parser::expression() { return logicalOr(); }

void Parser::block() {
    expect(TokenType::LBrace, "'{' expected");
    while (current().type != TokenType::RBrace && current().type != TokenType::Eof) statement();
    expect(TokenType::RBrace, "'}' expected");
}

void Parser::statement() {
    if (match(TokenType::Int) || match(TokenType::Float) || match(TokenType::Bool) ||
        match(TokenType::Char) || match(TokenType::String)) {
        // Keep the consumed type as a declaration marker; declaration syntax is type name [= expression].
        Token name = expect(TokenType::Id, "variable name expected");
        Value value;
        if (match(TokenType::Assign)) value = expression();
        else {
            TokenType ignored = tokens[pos - 1].type;
            (void)ignored;
            value = long long(0);
        }
        env.values[name.text] = value;
        expect(TokenType::Semicolon, "';' expected after declaration");
        return;
    }
    if (match(TokenType::Print)) {
        expect(TokenType::LParen, "'(' expected after print");
        Value value = expression();
        expect(TokenType::RParen, "')' expected");
        expect(TokenType::Semicolon, "';' expected after print");
        printValue(value);
        return;
    }
    if (match(TokenType::If)) {
        expect(TokenType::LParen, "'(' expected after if");
        Value condition = expression();
        expect(TokenType::RParen, "')' expected");
        bool take = truth(condition);
        if (take) {
            if (current().type == TokenType::LBrace) block();
            else statement();
        } else {
            if (current().type == TokenType::LBrace) {
                // Skip the first branch block.
                size_t depth = 0;
                do {
                    if (current().type == TokenType::LBrace) ++depth;
                    if (current().type == TokenType::RBrace) --depth;
                    ++pos;
                } while (depth > 0 && pos < tokens.size());
            } else {
                size_t before = pos;
                while (pos < tokens.size() && tokens[pos].type != TokenType::Semicolon &&
                       tokens[pos].type != TokenType::RBrace) ++pos;
                if (pos > before && current().type == TokenType::Semicolon) ++pos;
            }
        }
        if (match(TokenType::Else)) {
            if (take) {
                // Skip the else branch.
                if (current().type == TokenType::LBrace) {
                    size_t depth = 0;
                    do {
                        if (current().type == TokenType::LBrace) ++depth;
                        if (current().type == TokenType::RBrace) --depth;
                        ++pos;
                    } while (depth > 0 && pos < tokens.size());
                } else {
                    while (pos < tokens.size() && tokens[pos].type != TokenType::Semicolon) ++pos;
                    if (current().type == TokenType::Semicolon) ++pos;
                }
            } else {
                if (current().type == TokenType::LBrace) block();
                else statement();
            }
        }
        return;
    }
    if (match(TokenType::While)) {
        expect(TokenType::LParen, "'(' expected after while");
        size_t conditionPos = pos;
        (void)expression();
        expect(TokenType::RParen, "')' expected");
        size_t bodyPos = pos;
        for (;;) {
            pos = conditionPos;
            Value condition = expression();
            if (!truth(condition)) break;
            pos = bodyPos;
            if (current().type == TokenType::LBrace) block();
            else statement();
        }
        pos = bodyPos;
        if (current().type == TokenType::LBrace) {
            size_t depth = 0;
            do {
                if (current().type == TokenType::LBrace) ++depth;
                if (current().type == TokenType::RBrace) --depth;
                ++pos;
            } while (depth > 0 && pos < tokens.size());
        } else while (pos < tokens.size() && tokens[pos].type != TokenType::Semicolon) ++pos;
        if (current().type == TokenType::Semicolon) ++pos;
        return;
    }
    if (current().type == TokenType::LBrace) { block(); return; }
    if (match(TokenType::Id)) {
        std::string name = tokens[pos - 1].text;
        expect(TokenType::Assign, "'=' expected");
        Value value = expression();
        env.values[name] = value;
        expect(TokenType::Semicolon, "';' expected after assignment");
        return;
    }
    if (match(TokenType::Return)) {
        if (current().type != TokenType::Semicolon) (void)expression();
        expect(TokenType::Semicolon, "';' expected after return");
        return;
    }
    throw std::runtime_error("unknown statement starting with '" + current().text + "'");
}

int main(int argc, char** argv) {
    if (argc != 2) {
        std::cerr << "Usage: TriCoreCompiler.exe <source-file.tri>\n";
        return 2;
    }
    std::ifstream input(argv[1]);
    if (!input) {
        std::cerr << "Error: cannot open source file: " << argv[1] << "\n";
        return 2;
    }
    std::ostringstream buffer;
    buffer << input.rdbuf();
    try {
        Lexer lexer(buffer.str());
        Parser parser(lexer.scan());
        parser.run();
        return 0;
    } catch (const std::exception& error) {
        std::cerr << "Error: " << error.what() << "\n";
        return 1;
    }
}

