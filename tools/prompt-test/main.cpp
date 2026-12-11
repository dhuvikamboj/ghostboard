// Runs the keyboard's own generator (app/src/main/cpp/ghost_llm.cpp) on a computer, to tune prompts and grammars.
//   build:  cmake -S third_party/llama.cpp -B /tmp/lb -DLLAMA_CURL=OFF && cmake --build /tmp/lb --target llama -j
//           c++ -std=c++17 -O2 -Ithird_party/llama.cpp/include -Ithird_party/llama.cpp/ggml/include \
//               tools/prompt-test/main.cpp -L/tmp/lb/bin -lllama -Wl,-rpath,/tmp/lb/bin -o /tmp/prompt-test
//   run:    /tmp/prompt-test model.gguf prompt.txt [grammar.gbnf] [maxTokens]
#define GHOST_NO_JNI
#include "../../app/src/main/cpp/ghost_llm.cpp"
#include <cstdio>
#include <fstream>
#include <sstream>

static std::string slurp(const char *p) { std::ifstream f(p); std::stringstream s; s << f.rdbuf(); return s.str(); }

int main(int argc, char **argv) {
    if (argc < 3) { fprintf(stderr, "usage: %s model.gguf prompt.txt [grammar.gbnf] [maxTokens]\n", argv[0]); return 2; }
    llama_log_set([](ggml_log_level, const char *, void *) {}, nullptr);
    if (!ghost_load(argv[1], 4)) { fprintf(stderr, "can't load %s\n", argv[1]); return 1; }
    std::string out;
    bool ok = ghost_generate(slurp(argv[2]), argc > 3 ? slurp(argv[3]) : "", argc > 4 ? atoi(argv[4]) : 160, 0, out);
    printf("%s\n", out.c_str());
    return ok ? 0 : 1;
}
