#include <jni.h>
#include <algorithm>
#include <string>
#include <vector>
#include "llama.h"

struct Session { llama_model* model; llama_context* ctx; std::vector<llama_token> past; };
static const int N_CTX = 2048, N_BATCH = 256, MAX_REPLY = 512;

static std::string str(JNIEnv* e, jbyteArray a) {
    std::string s(e->GetArrayLength(a), '\0');
    e->GetByteArrayRegion(a, 0, s.size(), reinterpret_cast<jbyte*>(&s[0]));
    return s;
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_riam_ai_Llama_load(JNIEnv* e, jobject, jbyteArray path, jint threads) {
    llama_backend_init();
    auto mp = llama_model_default_params();
    mp.n_gpu_layers = 0;
    auto* model = llama_model_load_from_file(str(e, path).c_str(), mp);
    if (!model) return 0;
    auto cp = llama_context_default_params();
    cp.n_ctx = N_CTX; cp.n_batch = N_BATCH;
    cp.n_threads = threads; cp.n_threads_batch = threads;
    auto* ctx = llama_init_from_model(model, cp);
    if (!ctx) { llama_model_free(model); return 0; }
    return reinterpret_cast<jlong>(new Session{model, ctx});
}

extern "C" JNIEXPORT void JNICALL
Java_com_riam_ai_Llama_free(JNIEnv*, jobject, jlong h) {
    auto* s = reinterpret_cast<Session*>(h);
    llama_free(s->ctx); llama_model_free(s->model); delete s;
}

// Returns 0 = ok, 1 = message too long, 2 = inference failed.
extern "C" JNIEXPORT jint JNICALL
Java_com_riam_ai_Llama_generate(JNIEnv* e, jobject, jlong h, jobjectArray roles, jobjectArray texts, jobject cb) {
    auto* s = reinterpret_cast<Session*>(h);
    const llama_vocab* vocab = llama_model_get_vocab(s->model);
    jmethodID onToken = e->GetMethodID(e->GetObjectClass(cb), "onToken", "([B)Z");
    auto emit = [&](const char* p, int n) {
        jbyteArray a = e->NewByteArray(n);
        e->SetByteArrayRegion(a, 0, n, reinterpret_cast<const jbyte*>(p));
        bool go = e->CallBooleanMethod(cb, onToken, a);
        e->DeleteLocalRef(a);
        return go && !e->ExceptionCheck();
    };
    try {
        std::vector<std::string> r, t;
        for (int i = 0; i < e->GetArrayLength(roles); i++) {
            auto jr = (jstring) e->GetObjectArrayElement(roles, i);
            const char* c = e->GetStringUTFChars(jr, nullptr);
            r.push_back(c);
            e->ReleaseStringUTFChars(jr, c);
            auto jt = (jbyteArray) e->GetObjectArrayElement(texts, i);
            t.push_back(str(e, jt));
            e->DeleteLocalRef(jr); e->DeleteLocalRef(jt);
        }
        const char* tmpl = llama_model_chat_template(s->model, nullptr);
        std::vector<llama_token> tokens;
        while (true) {
            std::vector<llama_chat_message> m;
            size_t len = 1024;
            for (size_t i = 0; i < r.size(); i++) { m.push_back({r[i].c_str(), t[i].c_str()}); len += 2 * t[i].size() + 64; }
            std::vector<char> buf(len);
            const char* use = tmpl ? tmpl : "chatml";
            int n = llama_chat_apply_template(use, m.data(), m.size(), true, buf.data(), buf.size());
            if (n < 0) { use = "chatml"; n = llama_chat_apply_template(use, m.data(), m.size(), true, buf.data(), buf.size()); }
            if (n > (int) buf.size()) { buf.resize(n); n = llama_chat_apply_template(use, m.data(), m.size(), true, buf.data(), n); }
            if (n < 0) return 2;
            int count = -llama_tokenize(vocab, buf.data(), n, nullptr, 0, true, true);
            if (count <= 0) return 2;
            if (count <= N_CTX - MAX_REPLY) {
                tokens.resize(count);
                llama_tokenize(vocab, buf.data(), n, tokens.data(), count, true, true);
                break;
            }
            if (r.size() <= 2) return 1;
            // Drop the oldest turn, keeping the system prompt.
            do { r.erase(r.begin() + 1); t.erase(t.begin() + 1); } while (r.size() > 2 && r[1] != "user");
        }
        size_t keep = 0;
        while (keep < s->past.size() && keep + 1 < tokens.size() && s->past[keep] == tokens[keep]) keep++;
        if (!llama_memory_seq_rm(llama_get_memory(s->ctx), 0, keep, -1)) {
            llama_memory_clear(llama_get_memory(s->ctx), true);
            keep = 0;
        }
        s->past.resize(keep);
        for (size_t i = keep; i < tokens.size(); i += N_BATCH) {
            if (!emit("", 0)) return 0;
            int n = std::min<int>(N_BATCH, tokens.size() - i);
            if (llama_decode(s->ctx, llama_batch_get_one(tokens.data() + i, n)) != 0) {
                llama_memory_clear(llama_get_memory(s->ctx), true);
                s->past.clear();
                return 2;
            }
            s->past.insert(s->past.end(), tokens.begin() + i, tokens.begin() + i + n);
        }
        llama_sampler* smp = llama_sampler_chain_init(llama_sampler_chain_default_params());
        llama_sampler_chain_add(smp, llama_sampler_init_top_k(40));
        llama_sampler_chain_add(smp, llama_sampler_init_top_p(0.9f, 1));
        llama_sampler_chain_add(smp, llama_sampler_init_temp(0.7f));
        llama_sampler_chain_add(smp, llama_sampler_init_dist(LLAMA_DEFAULT_SEED));
        int result = 0;
        for (int i = 0; i < MAX_REPLY; i++) {
            llama_token tok = llama_sampler_sample(smp, s->ctx, -1);
            if (llama_vocab_is_eog(vocab, tok)) break;
            char piece[256];
            int n = llama_token_to_piece(vocab, tok, piece, sizeof(piece), 0, false);
            if (n > 0 && !emit(piece, n)) break;
            if (llama_decode(s->ctx, llama_batch_get_one(&tok, 1)) != 0) { result = 2; break; }
            s->past.push_back(tok);
        }
        llama_sampler_free(smp);
        return result;
    } catch (...) { return 2; }
}
