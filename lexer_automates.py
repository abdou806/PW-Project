"""
Methode 2 : analyseur lexical avec AUTOMATES A ETATS FINIS.

Les fonctions is_letter, is_digit, is_identifier et recognize_number sont
celles de l'enseignant (fichier Identifier.docx), conservees telles quelles.
Le reste du programme les utilise pour decouper le code en tokens, avec
le meme format de sortie que la methode 1 (expressions regulieres).

Utilisation :
    python lexer_automates.py              -> tape ton code, termine par une ligne FIN
    python lexer_automates.py mon_code.txt -> analyse un fichier

Pour voir les etats traverses par les automates, mets AFFICHER_ETATS = True.
"""
import sys
from collections import Counter

KEYWORDS = {"if", "else", "while", "int", "float"}

AFFICHER_ETATS = False   # True : affiche le chemin q0 -> q1 -> ... pour chaque lexeme


# ===================== CODE DE L'ENSEIGNANT (automates) =====================

def is_letter(c):
    return ("a" <= c <= "z") or ("A" <= c <= "Z")


def is_digit(c):
    return "0" <= c <= "9"


def is_identifier(word):
    if word == "":
        return False

    # Transition from q0 to q1
    if not (is_letter(word[0]) or word[0] == "_"):
        return False

    # Remain in accepting state q1
    for c in word[1:]:
        if not (is_letter(c) or is_digit(c) or c == "_"):
            return False

    return True


def recognize_number(word):
    if word == "":
        return None

    state = "q0"

    for c in word:
        if state == "q0":
            if "0" <= c <= "9":
                state = "q1"
            else:
                return None

        elif state == "q1":
            if "0" <= c <= "9":
                state = "q1"
            elif c == ".":
                state = "q2"
            else:
                return None

        elif state == "q2":
            if "0" <= c <= "9":
                state = "q3"
            else:
                return None

        elif state == "q3":
            if "0" <= c <= "9":
                state = "q3"
            else:
                return None

    if state == "q1":
        return "INTEGER"
    elif state == "q3":
        return "REAL"

    return None


# ===================== AJOUT : affichage des etats =====================

def identifier_states(word):
    """Chemin des etats de l'automate identificateur : q0 puis q1 pour chaque caractere."""
    return ["q0"] + ["q1"] * len(word)


def number_states(word):
    """Chemin des etats de l'automate nombre (meme logique que recognize_number)."""
    state = "q0"
    path = [state]
    for c in word:
        if state == "q0":
            state = "q1"
        elif state == "q1":
            state = "q1" if is_digit(c) else "q2"
        elif state == "q2":
            state = "q3"
        else:
            state = "q3"
        path.append(state)
    return path


def show_states(lexeme, path, token_type):
    if AFFICHER_ETATS:
        print(f"[automate] {lexeme!r} : {' -> '.join(path)}  =>  {token_type}")


# ===================== AJOUT : analyseur lexical base sur les automates =====================

def lexical_analysis(source_code):
    tokens = []
    errors = []

    n = len(source_code)
    i = 0
    line = 1
    column = 1

    def advance(text):
        """Met a jour la ligne et la colonne apres avoir lu 'text'."""
        nonlocal line, column
        for ch in text:
            if ch == "\n":
                line += 1
                column = 1
            else:
                column += 1

    while i < n:
        c = source_code[i]
        start_line = line
        start_column = column

        # Whitespace : ignore
        if c.isspace():
            advance(c)
            i += 1
            continue

        # Comment : ignore
        if source_code.startswith("//", i):
            j = source_code.find("\n", i)
            j = n if j == -1 else j
            advance(source_code[i:j])
            i = j
            continue

        # Number : automate recognize_number (plus long prefixe accepte)
        if is_digit(c):
            j = i
            while j < n and (is_digit(source_code[j]) or source_code[j] == "."):
                j += 1
            candidate = source_code[i:j]
            while recognize_number(candidate) is None:   # ex: "12." -> "12"
                candidate = candidate[:-1]
            end = i + len(candidate)

            # Un nombre directement suivi d'une lettre ou de _ (ex: 2x) est invalide
            if end < n and (is_letter(source_code[end]) or source_code[end] == "_"):
                k = end
                while k < n and (is_letter(source_code[k]) or is_digit(source_code[k])
                                 or source_code[k] == "_"):
                    k += 1
                word = source_code[i:k]
                errors.append(
                    f"Lexical error: invalid identifier {word!r} "
                    f"at line {start_line}, column {start_column}"
                )
                advance(word)
                i = k
                continue

            token_type = recognize_number(candidate)
            tokens.append((token_type, candidate, start_line))
            show_states(candidate, number_states(candidate), token_type)
            advance(candidate)
            i = end
            continue

        # Identifier or keyword : automate is_identifier
        if is_letter(c) or c == "_":
            j = i
            while j < n and (is_letter(source_code[j]) or is_digit(source_code[j])
                             or source_code[j] == "_"):
                j += 1
            word = source_code[i:j]
            if is_identifier(word):
                token_type = "KEYWORD" if word in KEYWORDS else "IDENTIFIER"
                tokens.append((token_type, word, start_line))
                show_states(word, identifier_states(word), token_type)
            advance(word)
            i = j
            continue

        # Operators, assignment, separators : q0 -> qf en un seul pas
        two = source_code[i:i + 2]
        lexeme = None
        if two in ("==", "!=", "<=", ">="):
            token_type, lexeme = "OPERATOR", two
        elif c in "+-*/<>":
            token_type, lexeme = "OPERATOR", c
        elif c == "=":
            token_type, lexeme = "ASSIGNMENT", c
        elif c in ";,(){}":
            token_type, lexeme = "SEPARATOR", c

        if lexeme:
            tokens.append((token_type, lexeme, start_line))
            show_states(lexeme, ["q0", "qf"], token_type)
            advance(lexeme)
            i += len(lexeme)
        else:
            errors.append(
                f"Lexical error: {c!r} "
                f"at line {start_line}, column {start_column}"
            )
            advance(c)
            i += 1

    # Count tokens of each type
    statistics = Counter(token[0] for token in tokens)

    return tokens, errors, statistics


# ===================== Lecture du code et affichage =====================

def read_code():
    """Lit le code depuis un fichier (argument) ou depuis le clavier."""
    if len(sys.argv) > 1:
        with open(sys.argv[1], encoding="utf-8") as f:
            return f.read()
    print("Tape ton code (termine par une ligne contenant seulement FIN).")
    print("FIN tout de suite = exemple de l'enseignant.")
    lines = []
    while True:
        try:
            line = input()
        except EOFError:
            break
        if line.strip() == "FIN":
            break
        lines.append(line)
    code = "\n".join(lines)
    return code if code.strip() else "int x = 10; // initialize x\nfloat y = 2.5;"


source = read_code()

tokens, errors, statistics = lexical_analysis(source)

print("TOKENS:")
for token in tokens:
    print(token)

print("\nLEXICAL ERRORS:")
if errors:
    for error in errors:
        print(error)
else:
    print("No lexical errors.")

print("\nTOKEN STATISTICS:")
print("Total tokens:", len(tokens))
for token_type, count in sorted(statistics.items()):
    print(f"{token_type}: {count}")
