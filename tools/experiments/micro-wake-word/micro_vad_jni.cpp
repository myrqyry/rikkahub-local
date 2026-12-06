// SPDX-License-Identifier: Apache-2.0
#include <jni.h>
#include <array>
#include <optional>
#include <memory>
#include <new>
#include <cstring>
#include "native_frontend.hpp"
#include "tensorflow/lite/micro/micro_interpreter.h"
#include "tensorflow/lite/micro/micro_mutable_op_resolver.h"
#include "tensorflow/lite/micro/micro_resource_variable.h"

namespace {
struct Stream {
    alignas(16) std::array<uint8_t,34328> model{};
    alignas(16) std::array<uint8_t,65536> arena{};
    tflite::MicroMutableOpResolver<12> ops;
    std::optional<tflite::MicroInterpreter> interpreter;
    micro_audio::FeaturePackets frontend;
    TfLiteTensor *input=nullptr,*output=nullptr;
    bool ready=false;
    bool init() {
        flatbuffers::Verifier v(model.data(),model.size());
        if(!tflite::VerifyModelBuffer(v))return false;
        auto* m=tflite::GetModel(model.data());
        if(m->version()!=TFLITE_SCHEMA_VERSION)return false;
        if(ops.AddCallOnce()!=kTfLiteOk||ops.AddVarHandle()!=kTfLiteOk||
           ops.AddReshape()!=kTfLiteOk||ops.AddReadVariable()!=kTfLiteOk||
           ops.AddConcatenation()!=kTfLiteOk||ops.AddStridedSlice()!=kTfLiteOk||
           ops.AddAssignVariable()!=kTfLiteOk||ops.AddConv2D()!=kTfLiteOk||
           ops.AddDepthwiseConv2D()!=kTfLiteOk||ops.AddFullyConnected()!=kTfLiteOk||
           ops.AddLogistic()!=kTfLiteOk||ops.AddQuantize()!=kTfLiteOk)return false;
        auto* alloc=tflite::MicroAllocator::Create(arena.data(),arena.size());
        if(!alloc)return false;
        auto* vars=tflite::MicroResourceVariables::Create(alloc,32);
        if(!vars)return false;
        interpreter.emplace(m,ops,alloc,vars);
        if(interpreter->AllocateTensors()!=kTfLiteOk||interpreter->inputs_size()!=1||
           interpreter->outputs_size()!=1)return false;
        input=interpreter->input(0);output=interpreter->output(0);
        ready=input&&output&&input->type==kTfLiteInt8&&input->bytes==120&&
            input->dims->size==3&&input->dims->data[0]==1&&input->dims->data[1]==3&&
            input->dims->data[2]==40&&output->type==kTfLiteUInt8&&output->bytes==1&&
            output->params.zero_point==0&&output->params.scale==1.f/256&&frontend.initialize();
        return ready;
    }
};
}
extern "C" JNIEXPORT jlong JNICALL Java_me_rerere_asr_providers_MicroVadNative_create(
    JNIEnv* env,jclass,jbyteArray model){
    if(!model||env->GetArrayLength(model)!=34328)return 0;
    auto s=std::unique_ptr<Stream>(new(std::nothrow) Stream);
    if(!s)return 0;
    env->GetByteArrayRegion(model,0,34328,reinterpret_cast<jbyte*>(s->model.data()));
    if(env->ExceptionCheck()||!s->init())return 0;
    return reinterpret_cast<jlong>(s.release());
}
extern "C" JNIEXPORT jbyteArray JNICALL Java_me_rerere_asr_providers_MicroVadNative_process(
    JNIEnv* env,jclass,jlong handle,jshortArray pcm){
    auto* s=reinterpret_cast<Stream*>(handle);
    if(!s||!s->ready||!pcm)return nullptr;
    const auto n=env->GetArrayLength(pcm);
    if(n<0||n>16000)return nullptr;
    std::array<int16_t,16000> samples;
    env->GetShortArrayRegion(pcm,0,n,samples.data());
    if(env->ExceptionCheck())return nullptr;
    std::array<jbyte,34> scores{};
    size_t count=0;
    s->ready=s->frontend.feed(samples.data(),n,[&](const auto& packet){
        if(count==scores.size())return false;
        std::memcpy(s->input->data.int8,packet.data(),packet.size());
        if(s->interpreter->Invoke()!=kTfLiteOk)return false;
        std::memcpy(&scores[count++],s->output->data.uint8,1);
        return true;
    });
    if(!s->ready)return nullptr;
    auto result=env->NewByteArray(static_cast<jsize>(count));
    if(result)env->SetByteArrayRegion(result,0,static_cast<jsize>(count),scores.data());
    else s->ready=false;
    return result;
}
extern "C" JNIEXPORT void JNICALL Java_me_rerere_asr_providers_MicroVadNative_destroy(
    JNIEnv*,jclass,jlong handle){delete reinterpret_cast<Stream*>(handle);}
