cmake_minimum_required(VERSION 3.22)
project(ghostllm C CXX)

# llama.cpp, CPU only, linked statically into one small JNI library.
set(BUILD_SHARED_LIBS OFF)
set(LLAMA_BUILD_COMMON OFF)
set(LLAMA_BUILD_TESTS OFF)
set(LLAMA_BUILD_TOOLS OFF)
set(LLAMA_BUILD_EXAMPLES OFF)
set(LLAMA_BUILD_SERVER OFF)
set(LLAMA_BUILD_APP OFF)
set(LLAMA_OPENSSL OFF)
set(GGML_NATIVE OFF)
set(GGML_OPENMP OFF)
set(GGML_LLAMAFILE OFF)
# ponytail: one ARM baseline (2017+ phones: dotprod, fp16); GGML_CPU_ALL_VARIANTS if older phones matter.
set(GGML_CPU_ARM_ARCH "armv8.2-a+dotprod+fp16")
add_subdirectory(${CMAKE_CURRENT_LIST_DIR}/../../../../third_party/llama.cpp llama)

add_library(ghostllm SHARED ghost_llm.cpp)
target_link_libraries(ghostllm llama log)
