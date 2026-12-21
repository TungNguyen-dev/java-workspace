# plugin-llm-chat

Dev Desk plugin `llm-chat`, using [tool-llm-core](../../../tool-core/tool-llm-core/README.md): chats with an LLM chosen by provider, model, effort and temperature (`LlmChatTool`).

Models and efforts in the form follow the chosen provider and model. Defaults come from `DEV_DESK_DEFAULT_PROVIDER`, `_MODEL`, `_EFFORT` and `_TEMPERATURE`. Messages that share a `conversation` name continue one conversation, kept in memory for one hour; `reset` clears it first.
