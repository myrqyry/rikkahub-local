# Vibe-Trading architecture comparison

Source review, 2026-12-11. Upstream reference: [HKUDS/Vibe-Trading](https://github.com/HKUDS/Vibe-Trading/tree/c7cd7c46a82762206e60f6db00f437e9456f9cdd), MIT. RikkaHub baseline: `99ece30bf408fbd16d6949597524d1f94d3bb3c6`. Meristem MCP baseline: `3d4246e`. No upstream code copied or installed; no runtime behavior changed. This is an investigation, not a replacement for the canonical architecture.

## Findings grounded in source

| Mechanism | Vibe-Trading | Current Meristem/RikkaHub |
| --- | --- | --- |
| Compact tool discovery | `agent/src/product/tool_loading.py`: catalog tiers, exact names, ranked keyword search and separate schema exposure. `tool_loading.json` holds policy. | `LiteRtToolPrefix.kt` has adaptive budgets, but the native path in `LiteRtProvider.kt` builds a separate first-60 list without using that budget. The omitted names are not discoverable through that list. |
| Execution authority | Deferred registry copies source policy; exposing schemas does not execute tools or add registry entries. | Keep existing capability broker and approval handling. `LiteRtToolBridge.runTool` looks up request tools and refuses approval-required calls; discovery must never alter these checks. |
| Generic kernel | Upstream `agent/src/kernel` separates generic loop, tool runner and state. | `GenerationHandler.generateInternal` passes tools into TextGenerationParams. `SimpleAgentRuntime` is exercised by the debug ADK hook, not the normal app chat path; changing only ADK ToolFilter would miss the main target. |
| Replay and interruption | `agent/src/session/thread.py`: sequenced JSONL, fsync, torn-tail handling and open-turn detection. File locking uses fcntl where available. | Existing Room-backed continuation/evidence stores are bound in DataSourceModule; AgentRunBootRecovery marks stranded runs process_lost and offers workflow checkpoints for manual continuation, never automatic effects replay. |
| Skill discovery | Successful load_skill can expose declared available tool schemas; unavailable names stay unavailable. | Meristem MCP already offers metadata-only skill_catalog and targeted get_skill, scoped to curated workspace sources. Do not replace this with unrestricted file access. |
| Durable memory | README describes authored USER.md, provenance-labelled notes, theses and journal. | Existing user/project memory proposal acceptance, evidence/continuation separation and user-owned configuration. Do not conflate the experimental in-memory ADK MemoryStore with persistent app memory. |

## Highest-value continuation

1. Start with the real LiteRT provider's native tool reference. Reuse the established context budget policy, test the actual prompt construction path (not only the policy helper), and avoid changing the authorized tool set just to save prompt space.
2. Design bounded, metadata-only discovery and exact schema inspection for the request's already-authorized registry. Prefer deterministic search over another model. A dropped catalog entry must remain discoverable without guessing its name. Respect permission, local/cloud and conversation boundaries. The SDK enumerates native ToolSet methods at conversation creation, so do not assume upstream's dynamically exposed OpenAI schemas can be copied directly into LiteRT.
3. Only after validating the native path, consider deferred schemas in the ordinary GenerationHandler provider loop. Preserve exact schemas, stable ordering, current approval behavior, and the existing effect broker. A skill's declared tools are requested references, not permission grants.
4. Evaluate replay/compaction against existing Room ledgers and verified checkpoints before changing storage. Preserve original evidence and make interruption explicit; replaying a conversation is not authorization to repeat a side effect. No JSONL migration is currently justified.
5. Provider catalog and research-project ideas warrant separate comparisons to the actual owning repos, not a new overlapping platform.

## Acceptance criteria before changing behavior

- Representative small-context requests fit the chosen prompt budget; report measured input usage rather than estimates as tokenizer counts.
- A tool omitted from the first prompt can be found and its exact schema retrieved without executing it.
- Discovery cannot expose disabled/unavailable tools, expand grants, share request state across conversations, or bypass user approval.
- Ordinary cloud/provider behavior remains unchanged until independently qualified.
- Exercise the actual generation path with a registered local model; compare completion success, tool selection accuracy, input cost and latency with the current baseline. A mocked loop alone is not proof of on-device quality.

## Limits and upstream references

The upstream implementation and tests were read, not executed. Its catalog budget is a tiered estimate, not an absolute bound: the final fallback tier can still exceed the requested estimate. Its README's 43% input reduction and 36% latency improvement at 16K are author-reported, not measurements on our device. Our actual model/provider behavior and full prompt budget have not been measured in this investigation. Do not port financial research, broker integrations, or trading execution as part of agent-runtime work.

Pinned upstream:
- [Deferred registry and search](https://github.com/HKUDS/Vibe-Trading/blob/c7cd7c46a82762206e60f6db00f437e9456f9cdd/agent/src/product/tool_loading.py)
- [Loading policy](https://github.com/HKUDS/Vibe-Trading/blob/c7cd7c46a82762206e60f6db00f437e9456f9cdd/agent/src/product/tool_loading.json)
- [Deferred loading tests](https://github.com/HKUDS/Vibe-Trading/blob/c7cd7c46a82762206e60f6db00f437e9456f9cdd/agent/tests/test_deferred_tool_loading.py)
- [Thread log](https://github.com/HKUDS/Vibe-Trading/blob/c7cd7c46a82762206e60f6db00f437e9456f9cdd/agent/src/session/thread.py)
