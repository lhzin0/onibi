cmake_minimum_required(VERSION 3.22)
project("onibi_discord")

find_package(discord_partner_sdk REQUIRED CONFIG)

add_library(
        onibi_discord
        SHARED
        discord_bridge.cpp
)

target_link_libraries(
        onibi_discord
        discord_partner_sdk::discord_partner_sdk
        jnigraphics
        log
)

target_compile_features(
        onibi_discord
        PUBLIC
        cxx_std_17
)
