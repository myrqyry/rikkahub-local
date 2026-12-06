// Host qualification only: scores, not wake decisions. Optional native PCM frontend.
#include <array>
#include <chrono>
#include <cstdio>
#include <cstring>
#include <fstream>
#include <vector>
#include <algorithm>
#include "tensorflow/lite/micro/micro_interpreter.h"
#include "tensorflow/lite/micro/micro_mutable_op_resolver.h"
#include "tensorflow/lite/micro/micro_resource_variable.h"
#ifdef MWW_PCM_FRONTEND
#include "native_frontend.hpp"
#endif

int main(int argc,char** argv){
    if(argc!=2)return 2;
    std::ifstream file(argv[1],std::ios::binary|std::ios::ate);
    const auto size=file.tellg();
    if(size<=0||size>1024*1024)return 2;
    std::vector<uint8_t> bytes(static_cast<size_t>(size));
    file.seekg(0);
    if(!file.read(reinterpret_cast<char*>(bytes.data()),size))return 2;
    flatbuffers::Verifier verifier(bytes.data(),bytes.size());
    if(!tflite::VerifyModelBuffer(verifier))return 2;
    auto* model=tflite::GetModel(bytes.data());
    if(model->version()!=TFLITE_SCHEMA_VERSION)return 2;
    tflite::MicroMutableOpResolver<13> ops;
    if(ops.AddCallOnce()!=kTfLiteOk||ops.AddVarHandle()!=kTfLiteOk||
       ops.AddReshape()!=kTfLiteOk||ops.AddReadVariable()!=kTfLiteOk||
       ops.AddConcatenation()!=kTfLiteOk||ops.AddStridedSlice()!=kTfLiteOk||
       ops.AddAssignVariable()!=kTfLiteOk||ops.AddConv2D()!=kTfLiteOk||
       ops.AddDepthwiseConv2D()!=kTfLiteOk||ops.AddSplitV()!=kTfLiteOk||
       ops.AddFullyConnected()!=kTfLiteOk||ops.AddLogistic()!=kTfLiteOk||
       ops.AddQuantize()!=kTfLiteOk)return 2;
    alignas(16) static std::array<uint8_t,65536> arena{};
    auto* allocator=tflite::MicroAllocator::Create(arena.data(),arena.size());
    if(!allocator)return 2;
    auto* vars=tflite::MicroResourceVariables::Create(allocator,32);
    if(!vars)return 2;
    tflite::MicroInterpreter interpreter(model,ops,allocator,vars);
    if(interpreter.AllocateTensors()!=kTfLiteOk)return 2;
    if(interpreter.inputs_size()!=1||interpreter.outputs_size()!=1)return 2;
    auto* in=interpreter.input(0);auto* out=interpreter.output(0);
    if(!in||!out||in->type!=kTfLiteInt8||in->bytes!=120||
       in->dims->size!=3||in->dims->data[0]!=1||in->dims->data[1]!=3||in->dims->data[2]!=40||
       out->type!=kTfLiteUInt8||out->bytes!=1||out->params.zero_point!=0||
       out->params.scale!=1.f/256)return 2;
    size_t count=0;double total_ms=0,max_ms=0;
    auto invoke=[&](const auto& feature){
        std::memcpy(in->data.int8,feature.data(),feature.size());
        const auto start=std::chrono::steady_clock::now();
        if(interpreter.Invoke()!=kTfLiteOk)return false;
        const double ms=std::chrono::duration<double,std::milli>(std::chrono::steady_clock::now()-start).count();
        ++count;total_ms+=ms;max_ms=std::max(max_ms,ms);
        return std::fwrite(out->data.uint8,1,1,stdout)==1&&std::fflush(stdout)==0;
    };
#ifdef MWW_PCM_FRONTEND
    micro_audio::FeaturePackets frontend;
    if(!frontend.initialize())return 2;
    std::array<uint8_t,320> pcm_bytes{};
    std::array<int16_t,160> samples{};
    for(;;){
        auto n=std::fread(pcm_bytes.data(),1,pcm_bytes.size(),stdin);
        if(std::ferror(stdin)||n%2)return 3;
        if(!n){if(std::feof(stdin))break;return 3;}
        for(size_t i=0;i<n/2;++i){
            int v=int(pcm_bytes[2*i])+(int(pcm_bytes[2*i+1])<<8);
            samples[i]=static_cast<int16_t>(v>=32768?v-65536:v);
        }
        if(!frontend.feed(samples.data(),n/2,invoke))return 4;
    }
#else
    std::array<uint8_t,120> feature{};
    for(;;){
        const auto n=std::fread(feature.data(),1,feature.size(),stdin);
        if(!n&&std::feof(stdin)&&!std::ferror(stdin))break;
        if(n!=feature.size()||std::ferror(stdin))return 3;
        if(!invoke(feature))return 4;
    }
#endif
    std::fprintf(stderr,"arena_bytes=%zu frames=%zu mean_ms=%.4f max_ms=%.4f\n",
        interpreter.arena_used_bytes(),count,count?total_ms/count:0,max_ms);
}
