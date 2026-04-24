# Portfolio Economy Plugin

This plugin is meant to be a showcase of my skills in plugin making, specifically with handling multiple instances, database management, race conditions, and most importantly, NMS packet handling across different versions of Minecraft.

## Features
While the features may not seem as many, they are all done from scratch to showcase my skills, each showing a different more unique aspect of plugin making. The features include:

- **Multiple Instances**: The plugin can handle multiple instances of itself running across different servers using Redis to make sure the balances are always in sync.
- **Database Management**: The plugin uses a MySQL database to store player balances, and it is designed to handle concurrent access and updates without data corruption.
- **NMS Packet Handling**: The plugin uses NMS (Net Minecraft Server) packet handling to do mainly two things, one is to render client-side NPCs and keep them tracked using the database, and another is to handle sign input for the players to interact with the Auction House and trades.
- **Auction House**: The plugin includes a custom-made Auction House system which allows you to list multiple items with custom prices and durations, there are 4 sorting filters as well, a search system could be implemented but for showcase purposes I decided to leave it out.
- **Trades**: The plugin also includes a trade system which allows the players to exchange items and money with each other safely, requires both parties to consent to the trade, and the money input is using NMS packets for sign input.
- **Balance System**: The plugin, obviously has a balance system, which is always shown on the right of the screen through the custom-made scoreboard, the balance is updated in real-time across all servers using Redis Pub/Sub.
- **Custom Stores**: The plugin allows you to easily create a custom NPC through the config file by giving it a custom name, skin, and a list of items, you can then easily spawn it using the `/npc` command, the NPC will then open a custom shop inventory with the items you defined in the config file, you can also set custom prices for each item.

## Notes on development
- The choice to make the plugin compatible with 1.20.6 and 1.21.11 was to prove my skills in handling NMS packets across different versions, which is a common challenge in Minecraft plugin development due to the frequent updates and changes in the Minecraft server code.
- Not using ProtocolLib was a deliberate choice to showcase my ability to handle NMS packets directly, which is a more complex and error-prone approach but allows for greater control and optimization.
- The plugin is designed to be modular and extensible, allowing for easy addition of new features
- Custom NPCs are rendered using NMS packets, and their data is stored in the database to keep track of them across server restarts and multiple instances.
- The plugin uses Redis Pub/Sub to synchronize player balances across multiple server instances in real-time,
- The Auction House and Trade systems are designed to be secure and user-friendly, with clear interfaces and safeguards against exploits and scams.
- The plugin is optimized for performance, with efficient database queries and minimal use of server resources, even with multiple instances running simultaneously.

## Video Showcase
[![Portfolio Economy Plugin Showcase](https://i3.ytimg.com/vi/FPg1lVHXWCU/maxresdefault.jpg)](https://youtu.be/FPg1lVHXWCU)

## Contact
If you would like to contact me for any reason, whether it's about this plugin or anything else, feel free to reach out to me on Discord: `@mx1d`