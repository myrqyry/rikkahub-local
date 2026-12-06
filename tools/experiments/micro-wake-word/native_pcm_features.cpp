#include "native_frontend.hpp"
#include <cstdio>
int main(){
    micro_audio::FeaturePackets frontend;
    if(!frontend.initialize())return 2;
    std::array<uint8_t,514> bytes{};
    std::array<int16_t,257> samples{};
    while(true){
        const auto n=std::fread(bytes.data(),1,bytes.size(),stdin);
        if(std::ferror(stdin)||n%2)return 3;
        if(n==0)return std::feof(stdin)?0:3;
        for(size_t i=0;i<n/2;++i){
            const int v=int(bytes[2*i])+(int(bytes[2*i+1])<<8);
            samples[i]=static_cast<int16_t>(v>=32768?v-65536:v);
        }
        if(!frontend.feed(samples.data(),n/2,[](const auto& packet){
            return std::fwrite(packet.data(),1,packet.size(),stdout)==packet.size()&&std::fflush(stdout)==0;
        }))return 4;
    }
}
