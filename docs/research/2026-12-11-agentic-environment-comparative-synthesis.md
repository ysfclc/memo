# Agentic environments: comparative research and Memo architecture synthesis

**Research date:** 11 December 2026  
**Repository:** `ysfclc/memo`  
**Status:** Research synthesis and proposed architecture. This document does not authorize implementation, a platform rewrite, or a change to Memo's Android product target.  
**Primary user direction:** Learn from the products; do not copy their code. Compare them with the existing Memo contract, preserve the identity of every product, and record the result in Memo first.

## 1. Executive synthesis

The products studied are converging on a different category from a chatbot with tools: a persistent agentic environment. The distinguishing capability is not simply a stronger model or a larger tool catalogue. It is the integration of:

1. Persistent personal context, goals and memory.
2. A model manager that can select appropriate intelligence for different parts of a job.
3. A durable execution controller that continues work across turns, sessions and time.
4. A real computer/runtime with browser, files, shell and application access.
5. A separately enforced trust boundary around credentials, network access and consequential actions.
6. Background observation and scheduled responsibilities.
7. A way to create or adapt tools and small applications when existing capabilities are insufficient.
8. A clear activity and evidence trail through which the user can inspect, redirect, approve, take over or stop.

The crucial separation is:

**Intelligence is not execution, and neither should own security policy.**

The model interprets and proposes. A deterministic orchestrator owns the run lifecycle. A capability/policy boundary decides what may execute. A runtime supervisor provides the computer or device in which the operation actually happens. A verifier checks the result independently. Durable storage retains the task, evidence and artifact state.

Memo's existing product contract already contains much of this philosophy: one outcome-first Talk entry point, models separate from capabilities, one shared execution lifecycle, user-controlled approvals, durable evidence and verified outcomes. The research does not justify replacing that foundation. It shows what needs to surround and strengthen it.

The most important extension explicitly requested in this session is that **Memo should let the user create and run small interactive applications inside Memo itself**, not merely produce code or a document describing an app. This belongs within Studio and must use the same execution, capability and safety architecture.

## 2. Scope, evidence quality and naming

This is a product/architecture study, not a code-porting exercise. Public product descriptions are treated as claims from their authors. Where source code is public, the implementation was inspected to test whether the advertised design is reflected in the code. Where source code is not public, internal implementation details remain unknown.

### Systems examined

| System | What was examined | Evidence level | Important limitation |
|---|---|---|---|
| **Meta Muse** | Product announcement, design article and technical security article | Official product and engineering descriptions; detailed security/runtime design published, but no complete product source repository | Meta's own account of its architecture; not an independent security audit |
| **OpenAI Dots** | Launch, December 2 expansion announcement and product/business descriptions | Official product documentation | No public implementation source or detailed public runtime diagram was found; do not invent internal design |
| **Grok Bot** | Teams/Enterprise architecture and security documentation | Official product/security documentation | Product implementation is not open source |
| **Ashhart OpenBOT** | `ashhart/OpenBOT` README, package, agent loop, approval gate, tool routing and VM contract | MIT-licensed public source inspected | Early 0.1.0; macOS packaged/tested target only; not a mature cross-platform product |
| **Jccrump OpenBot** | `jccrump/openbot` README, package structure, model gateway, decision gateway, approvals, database, compaction and sandbox contracts | Public source inspected | README describes an early alpha; some capabilities depend on optional external services |
| **CopilotKit OpenBot** | `CopilotKit/OpenBot` architecture, operating model, approvals and proactivity documentation | Public application source and documentation inspected | The application template is MIT; CopilotKit Intelligence is separately licensed |
| **Nightly Labs OpenBot** | Repository identity and license checked to disambiguate the name | Repository metadata/README | Separate local-first desktop product under PolyForm Noncommercial 1.0.0; not treated as an unrestricted code-reuse reference |

**OpenBot naming warning:** there are several unrelated repositories/products named OpenBot. The Grok Bot reimplementation matching the user's reference is [Ashhart/OpenBOT](https://github.com/ashhart/OpenBOT). It must not be confused with [CopilotKit/OpenBot](https://github.com/CopilotKit/OpenBot), [Jccrump/openbot](https://github.com/jccrump/openbot), or [Nightly Labs openbot](https://github.com/nightly-labs/openbot). They were studied as separate systems for different architectural lessons.

## 3. Comparative product analysis

### 3.1 Meta Muse — a personal agent with its own secure computer and tool-building ability

**Product behavior**

Muse accepts ordinary requests and longer-term goals. It can plan, operate a persistent computer/browser, connect to applications, continue work while the user is away, and surface results or requests for input. Its design emphasizes a continuous main conversation with side conversations for distinct contexts, multiple concurrent tasks, editable memory, a goal view and an activity view.

A particularly relevant design choice is that Muse can write code on its own computer and create task-specific tools. The published examples include interactive trackers, study guides, dashboards, web pages and documents. This is more than generating a code block: the computer is part of the agent's working environment, and creating the tool is one of the ways the agent gets a job done.

**Published runtime/security architecture**

Meta's security article gives the most detailed technical description found in this study:

- The agent harness, its workspace and its executable tools operate inside a Linux `systemd-nspawn` runtime cell.
- Root inside that cell is mapped to an unprivileged host identity. It has a separate root filesystem, a virtual network interface, filtered syscalls and a reduced capability set.
- Security-sensitive services sit outside the runtime cell so untrusted content processed by the agent cannot simply disable or impersonate them.
- Separate services handle inference safety, privileged connector execution, credential storage/surrogation, and authorization.
- A service called **Sentinel** is the sole authority for connector actions and network egress.
- The browser is mediated by a broker outside the runtime cell rather than giving the model unconstrained browser debugging access.
- Durable application state is separate from the runtime cell and credential store.

The credential boundary is especially important. The model and runtime receive surrogate credentials; a privileged boundary inserts the real secret only after the actual network request has been authorized. Connector code is executed in a separately constrained worker with explicit credential allowlists. A calendar worker cannot simply change an argument to obtain email credentials.

**Permission design**

Sentinel evaluates the actual connector/action scope and network request. It can allow, deny or ask. Approval is returned directly to the user interface and is bound to the connector, destination and purpose. Grants can have narrow lifetimes/scopes such as one-time, session, task or time-bounded. Meta also describes a taint-based approach: processes that have read user data lose low-friction auto-allow treatment for outbound requests unless they satisfy strict rules.

The design goal is not to interrupt every harmless read or local operation. It is to preserve flow for low-risk work while placing friction at meaningful consent boundaries.

**What Memo should learn**

- The runtime must not be trusted merely because it is running locally.
- Secrets should not enter model context or agent-controlled files.
- Security authorization must be independent from model reasoning.
- Network egress itself needs policy, not only tool-call approval.
- The browser/connector should be mediated through narrow broker interfaces.
- A generated app/tool must run in a constrained environment with explicit capabilities.
- Proactivity should have a high notification threshold; the agent should not turn every observation into an interruption.
- Memory and activity should be inspectable and editable by the user.

**What Memo should not assume**

Muse is a Meta-managed cloud product using Meta's models and connector ecosystem. Its technical article describes a sophisticated host/runtime split, but does not publish an open implementation Memo can adopt. Its architecture is a reference for boundaries and responsibilities, not a mandate to use `systemd-nspawn`, eBPF or Meta-specific services. Those techniques also have different feasibility and threat-model implications on Android and Windows.

Sources: [Meta announcement](https://about.fb.com/news/2026/09/introducing-muse-personal-ai-agent/), [How We Designed Muse](https://muse.ai/blog/how-we-designed-muse), [How We Built Safety Into Muse](https://muse.ai/blog/security-and-safety-for-ai-agents-our-approach-with-muse).

### 3.2 OpenAI Dots — continuous responsibilities, cross-channel context and independent review

**Product behavior**

Dots are described as always-on agents with their own cloud computer, persistent preferences, connected apps and ongoing responsibilities. They can keep multiple tasks moving, work across ChatGPT, Slack and Teams, report progress/questions, and use feedback to adapt to a user's standards. The December 2 update expands availability to the EEA, UK and Switzerland as well as other markets/plans.

The product's strength is not just task execution. It is continuity: the user can give an ongoing responsibility, return later, inspect recent results and delete tasks that are no longer wanted. A dot can keep track of commitments, notice changes, prepare updates and suggest next steps rather than waiting for the user to remember every follow-up.

**Proactivity and permissions**

The September product description distinguishes proactive research from action. When the user is not actively working with a dot, proactive research uses connected apps with read-only restrictions; that path cannot send messages, change app content or control the user's computer. When actual account-affecting actions are proposed, Dots use a separate Auto-review step against the user's instructions, custom rules and safety requirements. The system can proceed, ask the user or block. Certain sensitive tasks remain user-only.

This is a useful layered approach:

- Background observation can be useful without having write authority.
- Permission rules should express what may be done independently, what requires approval and what is prohibited.
- A separate reviewer can challenge the proposed action, but deterministic policy still needs to enforce access and permissions.
- Activity needs to show ongoing responsibilities and the results they produced.

The December 2 launch page also describes connected app/plugin access, ongoing monitoring, recent-result review and user control. It does not disclose the detailed internals of the cloud computer, scheduler or Auto-review model.

**What Memo should learn**

- Model the user's request as a durable responsibility when it has a continuing goal, not as a one-off chat turn.
- Maintain tasks/goals across conversations and app surfaces.
- Separate read-only monitoring from action-taking.
- Use an independent action-review stage for risky or account-affecting operations, in addition to deterministic enforcement and human approval.
- Carry context across channels without duplicating the underlying task or source of truth.
- Learn from user feedback, but make the learned preference and its source visible.
- Let users inspect, redirect, pause and remove ongoing work.

**What Memo should not assume**

Dots are frontier-model and cloud-computer dependent. Public material does not disclose enough to reproduce the internal architecture or claim parity. The published claims about model choice, app ecosystem and persistent activity are product-level evidence, not proof of a particular orchestrator design.

Sources: [Introducing dots, September 29](https://openai.com/index/introducing-dots/), [Bringing dots to more people, December 2](https://openai.com/index/bringing-dots-to-more-people-in-chatgpt/), [Dots for Business](https://openai.com/business/dots/).

### 3.3 Grok Bot — server-side harness, per-user Firecracker computer and policy outside the model

**Published architecture**

Grok Bot's documentation describes four trust boundaries:

1. The user's device, used for conversation, review and approval.
2. The service layer, which runs the agent harness and stores conversations, uploaded files, memories, routines and connector tokens.
3. A dedicated Bot computer, described as a Firecracker microVM per user, with durable browser, shell and file state.
4. External services: model providers, allowed MCP connectors and websites subject to network rules.

The agent harness runs outside the microVM. The microVM is the computer, not the policy authority or conversation database. A user's Bot cannot access another user's computer. Team Bots in shared contexts are a documented exception with a shared computer, so their access boundary is different.

**Identity, tools and credentials**

Bots inherit the user's permissions through connected accounts. The docs state that connector OAuth tokens do not reach the Bot computer/model, and browser logins use a vault/secure-form mechanism by reference. API keys and tokens are kept in secret cards rather than conversation context. The agent can use only the connectors and logins granted to it.

**Actions and oversight**

A separate Auto-review model checks risky actions. Human approvals are layered on top. Rules can require asking first, automatically allow narrowly defined actions, or deny. Scheduled routines can run without the user's device being involved; idle computers can hibernate and wake on a tool call. Network egress, connector access and local-machine execution have separate controls.

**What Memo should learn**

- Keep the agent harness/control plane separate from the computer that executes shell/browser work.
- Give a task only the user's explicitly granted app identities.
- Keep secrets out of the model and execution environment when a broker can perform the authenticated operation.
- Keep scheduled responsibility execution alive independently of the phone's foreground UI.
- Make the computer lifecycle explicit: create, start, suspend/hibernate, resume, inspect and destroy.
- A microVM is a stronger boundary for untrusted code than assuming a container is sufficient.

**What Memo should not assume**

Grok Bot is a hosted, US-based service. The documentation does not offer a self-hosted local runtime. Its use of Firecracker is a useful isolation reference, not a platform requirement for Memo. The documented shared-computer behavior for team Bots also shows why isolation scope must be designed explicitly rather than assumed.

Sources: [Grok Bot for teams and enterprises](https://docs.grok.com/grok-bot/teams-and-enterprises), [Grok Bot security overview](https://docs.grok.com/grok-bot/security).

### 3.4 Ashhart OpenBOT — local-first multi-agent desktop, CLI harnesses and private computers

This is the public repository that specifically calls itself a reimplementation of GrokBot: [ashhart/OpenBOT](https://github.com/ashhart/OpenBOT). Its README labels the project early (0.1.0) and says the packaged/tested target is macOS.

**Actual architecture found in source**

- Electron desktop application with a main process, narrow preload API and React renderer.
- The app does not ship a model. It either launches installed agent CLIs (OpenCode, Claude, Codex, Pi, Droid) or calls configured provider APIs.
- The backends are normalized behind a common streaming/tool-call interface, but agent CLI backends may own their own tool loop. The app distinguishes its own orchestration mode from a supervised external-CLI mode to avoid executing the same tool call twice.
- Conversations can include multiple Bots with distinct persona, backend, model, tools and memory. Handoffs use a small explicit protocol; independent delegation is tracked as separate background work.
- Projects group chats, Bots, working directories and a kanban board. Skills are discovered from existing CLI skill directories and can be installed into a shared skills location.
- Tasks, routines, activity, memory, projects, sessions, groups and settings persist locally as separate JSON documents. Writes are debounced and atomic; unparsable documents are quarantined instead of silently overwritten.
- The tool registry exposes file, shell, fetch, search, memory, handoff and computer-use capabilities. Each Bot receives only its selected tools.
- Approval policies are evaluated before tool execution. Deny rules take precedence; destructive and irreversible actions are forced through approval. A tool's mutating capabilities are withheld from the model as well as refused again during execution.
- A managed Bot VM is a separate lightweight Linux VM per Bot using Apple's Virtualization.framework and Apple's open-source `container` runtime. It is not a Docker container sharing the host kernel. It contains a persistent workspace, Chromium and an X11 desktop. The same daemon contract can be served by an external VM.
- The coordinator authenticates to each guest daemon using a per-VM token and VM identity. Missing runtime capabilities remove the corresponding tools and direct calls fail closed rather than silently falling back to the host.
- Human takeover stops the Bot before forwarding human input, avoiding two controllers driving the same screen. Human-only administration is separated from the model's normal tool set.

**Important source-backed limitations**

The README explicitly says local shell/file operations on the user's Mac are not sandboxed; they run as the user under approval, denylist and workspace-containment checks. The managed VM path is macOS-only and requires Apple silicon/macOS 26+ in the documented setup. Windows/Linux are not built or tested. The project does not ship a model. It is an agent-CLI/API desktop shell, not a mature local-inference/model-hosting platform. Its lightweight guest desktop is not a general GPU workstation. Supervised CLI runs have an idle timeout but do not share the app's same iteration cap. The README calls the project early.

**What Memo should learn**

- A local-first product can delegate reasoning to compatible local agent CLIs rather than hardwire one model vendor.
- The agent backend interface should be replaceable and have truthful feature/readiness detection.
- The execution target should be an explicit runtime with a capability contract; unavailable capabilities must not silently run on the host.
- Human takeover, per-Bot workspaces, task tracking and activity history make the computer understandable and usable.
- Local persistence needs atomic writes, corruption handling and explicit data directories.
- Different agent harnesses require explicit ownership rules: either the harness owns the loop, or Memo owns it; never both.

**What Memo should not copy as a product decision**

The multi-Bot desktop UI, JSON-per-entity storage choice, Apple-specific VM provisioning and macOS-only support are implementation choices of an early developer tool. They do not automatically fit Memo's Android-first product contract or encrypted Work graph.

Sources: [Ashhart OpenBOT README and limitations](https://github.com/ashhart/OpenBOT), [agent loop](https://github.com/ashhart/OpenBOT/blob/main/src/main/agent/loop.ts), [approval gate](https://github.com/ashhart/OpenBOT/blob/main/src/main/agent/approval.ts), [VM contract](https://github.com/ashhart/OpenBOT/blob/main/docs/VM_CONTRACT.md).

### 3.5 Jccrump OpenBot — practical model gateway, decision model and sandbox contracts

[Jccrump/openbot](https://github.com/jccrump/openbot) is another Grok Bot-style project, separate from Ashhart's. Its README describes an early alpha whose core loop works end-to-end on macOS Apple Silicon.

Relevant architectural findings:

- It offers model-provider presets including local endpoints such as Ollama and LM Studio, plus remote model providers.
- Its gateway normalizes OpenAI-compatible streaming chat, tool calls, reasoning deltas and token usage.
- It contains model capability metadata such as vision support and context-window size. The current implementation uses model-family matching rules; this is useful evidence of the need for capability metadata but also demonstrates the maintenance risk of relying only on static name patterns.
- It has an optional, separate decision model (Jev) for quick structured decisions, browser research decisions and prompt-injection screening, with a fallback to the main model if the optional service is unavailable.
- Conversation context compaction is based on the model context window and preserves recent messages/tool results while summarizing older history.
- A SQLite database stores bots, threads, messages, providers, memories, approvals, workspaces, routines, routine runs and todos. Database files/directories are permission-restricted on POSIX systems.
- A sandbox abstraction exposes browser, desktop, shell, file and lifecycle contracts independently from the agent's model gateway.
- The sandbox interface includes network-policy support. A model gateway, decision gateway and sandbox abstraction are separately named packages.

**What Memo should learn**

- Provider normalization and model capability profiles are useful. A model is not defined only by its name; Memo needs to know what it can actually do.
- A small/fast decision model can be a specialist service, but it should be optional and bounded, not a security authority.
- Context compaction should preserve goals, decisions, constraints, file paths, source references, outputs and unresolved work, not just shorten text.
- A durable local database is more appropriate than treating a giant conversation transcript as the source of truth.
- The agent loop should call a stable sandbox interface, not bind product logic to one VM vendor.

**Risks and caveats**

The repository is explicitly early alpha. Its optional decision model is a third-party hosted service, so it is not a fully local-only design. The use of model-name pattern tables is a prototype approach; Memo should prefer model/runtime capability metadata plus empirical self-tests and truthful fallbacks.

Sources: [Jccrump OpenBot README](https://github.com/jccrump/openbot), [model capabilities](https://github.com/jccrump/openbot/blob/main/packages/gateway/src/model-capabilities.ts), [OpenAI-compatible gateway](https://github.com/jccrump/openbot/blob/main/packages/gateway/src/openai-compatible.ts), [decision settings](https://github.com/jccrump/openbot/blob/main/packages/core/src/decision.ts), [approval broker](https://github.com/jccrump/openbot/blob/main/packages/core/src/approvals.ts), [context compaction](https://github.com/jccrump/openbot/blob/main/packages/core/src/compaction.ts), [sandbox contract](https://github.com/jccrump/openbot/blob/main/packages/sandbox/src/types.ts).

### 3.6 CopilotKit OpenBot — product primitives, AG-UI boundaries and routines

[CopilotKit/OpenBot](https://github.com/CopilotKit/OpenBot) is a different product: a modular self-hostable workspace for AI coworkers. Its docs are unusually explicit about the objects a user needs to understand:

| Primitive | User question |
|---|---|
| Conversation | How do I give it work? |
| Routine | When does it work without being asked? |
| Memory | What does it know about me and my work? |
| Skill | What repeatable method does it know? |
| App/connector | Which services can it reach? |
| Computer | Where does it browse, run commands and keep files? |
| Approval | When does it stop and ask me? |
| Activity | What did it do? |

The architecture separates React clients, an API server, Bot/AG-UI endpoints, per-Bot computer containers supervised by a runtime service, PostgreSQL, artifact object storage and CopilotKit Intelligence. Tool calls pass through the server gateway, which resolves the actor/target, applies policy, records audit and only then forwards an action to the computer. Routines and background tasks are server-owned rather than tied to the UI being open.

Its documentation distinguishes **proactivity** (read-only checks that report what needs attention) from **routines** (work that performs actions). A Chief-of-Staff-style view consolidates what needs the user. Feedback on what was or was not useful changes future prioritization.

**Licensing boundary**

The OpenBot application template is MIT-licensed, but CopilotKit Intelligence—the service described as providing durable threads, memory, Automatic Learning and governance—is separately licensed. Its own README lists local personal evaluation requirements and a production license for Kubernetes deployment. It is therefore not accurate to treat every architectural component as an unrestricted open-source dependency.

**What Memo should learn**

- Give each system primitive a simple user-facing meaning; avoid turning every technical service into a navigation destination.
- Separate memory from skills, and skills from permissions.
- Keep the API/policy gateway between model/agent tool calls and computers.
- Distinguish read-only proactive checks from action-taking routines.
- Make background work durable and visible, not dependent on a chat screen remaining alive.
- Reuse an agent protocol such as AG-UI only if it solves an interoperability need; the protocol does not replace Memo's own security, execution and data contracts.

Sources: [OpenBot README/licensing](https://github.com/CopilotKit/OpenBot), [architecture](https://github.com/CopilotKit/OpenBot/blob/main/docs/architecture.md), [How OpenBot works](https://github.com/CopilotKit/OpenBot/blob/main/docs/how-openbot-works.md), [proactivity](https://github.com/CopilotKit/OpenBot/blob/main/docs/proactivity.md), [approvals](https://github.com/CopilotKit/OpenBot/blob/main/docs/approvals.md).

### 3.7 Nightly Labs OpenBot — same name, separate license

[Nightly Labs openbot](https://github.com/nightly-labs/openbot) describes a local-first desktop workspace for persistent AI teammates, with Codex/Claude/Grok agents, task queues, workspaces, browser control and collaboration. Its repository metadata identifies **PolyForm Noncommercial 1.0.0**, not a permissive MIT-style license. It is useful as a product/naming comparison, but is not treated as a code-reuse candidate and is not the Grok Bot reimplementation above.

## 4. Cross-product comparison

| Dimension | Muse | Dots | Grok Bot | Ashhart OpenBOT | Memo current contract/source |
|---|---|---|---|---|---|
| Primary model | Muse/Meta model family | OpenAI model family, multiple models for parts of work | Grok/hosted model stack | Bring installed CLIs or provider API | On-device local model and explicitly permitted frontier options |
| Local-first | No; managed cloud product | No; managed cloud product | No; hosted service | Yes for app/data and host operations; model not bundled | Local-first data and inference are binding, but current on-device capability is limited |
| Persistent computer | Dedicated secure VM | Own cloud computer | Firecracker microVM per user | Per-Bot managed Linux VM or host/browser target | Browser and Android runtimes are partial; no complete user computer environment |
| Harness vs computer | Agent runtime cell separated from host security services | Public implementation details not disclosed | Agent harness outside per-user microVM | Desktop coordinator/harness controls separate VM daemon | Shared execution engine exists; runtime composition remains fragmented |
| Credentials | Brokered/surrogate, model does not see secrets | Saved credentials referenced without showing values | Vault/connectors keep tokens away from model/VM | OS credential store and per-VM token | Android Keystore stores some provider credentials; a general credential broker is not implemented |
| Network policy | Sentinel controls egress | Product-level controls; internals not disclosed | Network Controls and connector rules | Tool policy/approval; README notes broad internet access via VM unless constrained; local Mac path is not a sandbox | No universal egress/policy gateway yet |
| Approval | Sentinel, narrow scope and duration | Independent Auto-review plus user approval | Independent Auto-review plus user approval | App approval policies and action previews | Exact action/payload/destination approval and deterministic policy are binding; implementation coverage is partial |
| Background work | Goals/tasks continue and surface meaningful changes | Always-on responsibilities, read-only proactive research | Server-side routines; VM wakes as needed | Routines/background tasks and activity events | Persistent run foundation partial; no complete proactivity/task scheduler |
| Memory/learning | Editable memory and user control | Preference learning and feedback | Persistent memory/routines | Per-Bot memory; local documents | Work graph/evidence/memory model specified; learning promotion and unified retrieval incomplete |
| App/tool creation | Writes code and builds task-specific tools/apps | Can create apps as part of ongoing work; public internals limited | Strong computer/browser operation; no public app-builder architecture described | Can use shell/tools and CLI; not a polished general mini-app studio | Studio creates artifact drafts; interactive app studio not implemented |
| User visibility | Goals, activity, memory, permissions | Activity view, tasks/results and feedback | Conversation, screen, audit, approvals | Tool cards, activity, screen takeover, files/terminal | Talk/Live/Work/Studio model is specified; real cross-runtime Live is incomplete |
| Open implementation | No | No | No | MIT source, early macOS target | Memo's own implementation |
| Main lesson | Runtime and policy separation | Persistent responsibilities and feedback | Per-user isolation and harness separation | Local ownership and explicit computer contracts | Preserve the one-engine/user-control foundation; fill missing runtime, model-management and app-studio layers |

## 5. What Memo already established — and what the source actually contains

### 5.1 Product identity remains unchanged

Memo's binding product contract defines Memo as a personal AI operating agent for Android. It is outcome-first, local-first, works across the user's information, models, websites and Android apps, produces real work, and keeps the user in control. Its primary surfaces remain Talk, Live, Work and Studio.

The governing invariant is one canonical intent-to-outcome path. Models provide intelligence; browser, Android, code, files and workspace functions are capabilities. Deterministic code owns validation, permissions, approvals, budgets, cancellation, idempotency, durable state and verification. Plans are proposals, not execution.

This is unusually aligned with the strongest ideas from Muse and Grok Bot. The shortcoming is not that Memo has the wrong core principle. It is that the current implementation has not yet connected enough real runtimes and capabilities to make the principle feel like a complete environment.

### 5.2 Verified source baseline from the repository

The repository's 2 December product-coherence audit and subsequent mainline search/source reads establish the following baseline:

- `AgentExecutionEngine` is a real bounded model-directed decision/action/observation loop.
- The engine validates tool schemas, refreshes adapter readiness before decisions, applies approval callbacks, records lifecycle events and requires an adapter postcondition verifier before reporting successful execution.
- Talk currently supplies a narrow workspace/browser adapter set. It is not a universal browser, desktop, Android-app, code, file, social or media executor.
- Typed TaskSpec graph proposals can be validated and saved as Work drafts. Work has a durable node journal and a constrained local-model dispatch path, but it is not a general cross-runtime DAG scheduler.
- BrowserWorkflow, Council, native Accessibility automation and the Talk engine still have separate specialist execution paths. Some should become adapters; they must not become competing product engines.
- Execution composition is still partly assembled at the Talk UI boundary rather than a single app-owned execution host.
- The main workspace is encrypted and Android Keystore-backed. Legacy native automation state remains in a separate store; no storage merge should be attempted without the audited migration/rollback process.
- `LocalModelRunner` uses LiteRT-LM, a single-thread executor and mutex to serialize engine operations. It tries GPU first and falls back to CPU for supported failures. This is an actual on-device model execution path, but not a full hardware-aware model fleet manager.
- Provider credentials in `ProviderSettingsStore` are encrypted using Android Keystore. That store is not yet the equivalent of Muse's general-purpose credential broker and egress authorization system.

This means we should not build a second orchestrator, second event journal, second approval ledger or parallel workspace store. The existing engine and encrypted Work model are valuable foundations. The next architecture should give them a stable runtime host and real capabilities rather than replace them with a fresh agent framework.

Source baseline: [Memo Product Contract](../MEMO_PRODUCT_CONTRACT.md), [AI Execution Invariants](../AI_EXECUTION_INVARIANTS.md), [2 December product-coherence audit](../audits/2026-12-02-product-coherence-audit.md), [AgentExecutionEngine](https://github.com/ysfclc/memo/blob/main/core/src/main/kotlin/app/memo/android/orchestration/AgentExecutionEngine.kt), [AgentCapabilityRegistry](https://github.com/ysfclc/memo/blob/main/core/src/main/kotlin/app/memo/android/orchestration/AgentCapabilityRegistry.kt), [LocalModelRunner](https://github.com/ysfclc/memo/blob/main/app/src/main/java/app/memo/android/ai/LocalModelRunner.kt), [ProviderSettingsStore](https://github.com/ysfclc/memo/blob/main/app/src/main/java/app/memo/android/ai/ProviderSettingsStore.kt).

### 5.3 The mismatch

Memo's product contract says the user can state an outcome and Memo will assemble the right intelligence and capabilities. The current app can only execute a small fraction of that promise from Talk. The gap is not solved by adding more prompt instructions or more screens.

The missing platform capabilities are:

1. A truthful model/runtime manager that can choose among on-device, user-hosted local and explicitly permitted remote models.
2. A runtime supervisor that provides safe, persistent computers and isolated workspaces to the canonical engine.
3. A single capability registry that composes only adapters that are actually callable now.
4. A policy/credential/network boundary outside the model and untrusted execution cell.
5. Durable long-running responsibilities, event triggers, read-only monitoring and meaningful notifications.
6. A true Studio app builder and isolated mini-app runtime.
7. One coherent activity timeline with steering, queueing, takeover, approval and recovery.

## 6. Proposed Memo architecture — original synthesis

This section is an architectural recommendation derived from the comparisons and Memo's existing contract. It is not a claim that these modules exist, and it is not an approval to implement all of them at once. The existing Android-first product definition remains in force unless the user explicitly changes it.

### 6.1 Separate the four planes

**A. Intelligence plane**

A Model Manager owns discovery, capability metadata, routing and resource management for local and optional remote models. It is not the workflow executor.

Each model/runtime profile should expose truthful properties such as:

- provider and runtime location: Android device, user-owned computer/server, or explicitly permitted remote endpoint;
- model identifier, version, quantization and actual file/runtime requirements;
- estimated/observed memory use, load time and generation latency;
- context window and supported input modalities;
- tool/function-calling and structured-output reliability;
- streaming, cancellation and concurrency support;
- whether model output is local or will leave the device;
- current readiness, health and resource pressure.

Routing should be **capability- and resource-based**, not a fixed map from product domain words to model names. A quick extraction/triage operation may use a smaller fast local model; a longer plan or code-generation task may need a stronger local model on a computer; a user-approved frontier model may be used where local capability is inadequate. The model selected for a stage should be recorded with the run.

For Memo, three provider classes are conceptually useful:

1. **On-device inference:** retain the existing LiteRT path for supported model sizes and low-latency/private tasks.
2. **User-owned local inference host:** a replaceable service adapter for larger local models (for example, compatible Ollama, LM Studio or llama.cpp server endpoints) on a computer the user controls. This is a proposed extension, not existing Memo behavior.
3. **Remote intelligence:** explicit opt-in API or visible, authenticated browser/app routes. No silent cloud fallback and no implicit disclosure of private Work context.

Model size must be matched to the actual device/runtime. The Android app must not pretend a mobile device is a high-memory workstation; a connected local computer can host larger models while Android remains the control surface. Exact model families, quantizations and a desktop host target remain to be tested before they become decisions.

**B. Orchestration plane**

Memo's existing `AgentExecutionEngine` remains the canonical execution lifecycle. The missing work is to make the application own model/capability composition and run ownership consistently, not to create another loop.

The orchestrator should own:

- the durable run ID and user intent;
- context assembly from permitted sources;
- plan proposal/validation for complex outcomes;
- capability selection and readiness manifest;
- iteration, time, resource and external-action budgets;
- state transitions, cancellation, pause, steering and queue semantics;
- approval requests and their exact action envelopes;
- event journaling, recovery and re-planning;
- independent postcondition verification;
- final artifact/result and source provenance.

A multi-agent arrangement can be used when work is genuinely parallel or benefits from specialist expertise. It is optional. The default should be one coordinator assigning bounded subtasks, with each participant's model, runtime, capabilities and results recorded. Simple tasks should not pay the complexity cost of a multi-agent council.

**C. Execution plane**

A Runtime Supervisor provides the actual place where work happens. It should expose one stable contract while allowing different implementations:

- Android device/app runtime with its OS permissions and foreground/takeover constraints;
- browser runtime with a persistent, task/user-authorized profile and visible screen/takeover;
- local project/workspace runtime for files, code, shell, builds and tests;
- isolated computer runtime for untrusted web content, code execution or higher-risk work;
- mini-app runtime for applications created inside Studio;
- external/local service adapters where there is a supported interface.

A useful target is a **persistent personal environment with scoped workspaces**, not a single unbounded process with access to everything. Keep durable user-approved data and browser/profile state where continuity requires it. Give individual tasks/projects separate working directories and permission manifests. For untrusted code or tasks that need stronger separation, use an isolated VM/sandbox. Do not choose Docker, WSL2, Hyper-V, Firecracker, a native process, or another technology before checking the actual host OS, virtualization availability and threat model.

The runtime contract must report actual capabilities, authentication, health and resource limits. If the requested capability is missing, it must be unavailable. It must never silently fall back from an isolated runtime to the host machine.

**D. Trust and policy plane**

A separate, deterministic policy boundary is the strongest lesson from Muse and Grok Bot. A model that can read user data and reach the internet is exposed to prompt injection and data-exfiltration risk. A system prompt or a second model alone cannot solve this.

The proposed boundary contains:

- a credential broker that stores secrets using OS-protected storage and returns scoped handles/surrogates, never raw values to the model;
- connector workers that possess only the credentials and operations they need;
- an action-policy service that validates identity, capability, effect, scope and destination;
- an egress broker/proxy that can enforce allowed destinations and reject SSRF/private-network pivots;
- exact-content/destination approvals for consequential actions;
- a durable audit record with decision, actor, purpose, payload hash, scope, result and evidence.

The existing Memo rule remains: deterministic code owns authorization, and every consequential action approval is bound to its exact action, target, payload and scope. An independent reviewer model can add scrutiny but cannot grant itself access or override the policy service.

### 6.2 Model/runtime supervision: the part that makes local AI usable professionally

A local model is not automatically a reliable agent manager. Memo needs to manage the conditions under which a model can work.

The Model Manager should:

1. Inspect runtime readiness and resource availability before selecting a model.
2. Load the selected model only when required; track model residency and memory pressure.
3. Serialize or schedule operations according to runtime limits rather than running several GPU contexts blindly.
4. Distinguish a model's ability to answer text from its ability to follow a tool protocol, use vision, reason over a long context or generate code.
5. Apply context compaction that preserves the user's goal, constraints, decisions, relevant file/source references, tool results and unresolved work.
6. Keep bounded generation/tool budgets and timeouts.
7. Measure latency, failure rate, token/resource use and structured-action validity for each model.
8. Route to another **permitted local** model when the selected local runtime fails, where an alternative is configured.
9. Ask before routing private context to a remote model. A remote route must never be a silent fallback.
10. Record the actual runtime and model used at every stage.

The current LiteRT runner already serializes inference and has a GPU-to-CPU fallback. That is a useful local-model foundation, not a substitute for model discovery, capability profiling, hardware budgets, multiple local runtimes or cross-device scheduling.

### 6.3 Memory and learning should be separated by purpose

One ever-growing conversation transcript is not a memory architecture. The systems studied suggest keeping distinct records:

- **Task state:** current objective, constraints, current step, blockers and next action.
- **Working/episodic history:** what happened during a specific task/run, with references to raw events and results.
- **Personal facts and preferences:** stable context the user has confirmed or that has a clear source, confidence and review status.
- **Procedural skills:** repeatable methods, instructions and recipes with versions and tests. A skill is not a permission grant.
- **World/relationship graph:** people, organizations, projects, commitments, opportunities, sources and artifacts with provenance.
- **Feedback/learning record:** what the user corrected, approved, rejected or marked useful. Promotion into stable preference/skill memory should be reviewable and reversible.

Memory retrieval should provide a small, inspectable context manifest for a task; it should not dump the entire workspace into every prompt. Conflicts and stale facts should be surfaced rather than silently resolved. User corrections must be durable project knowledge, consistent with the existing Input Ledger.

### 6.4 Goals, proactivity and background work

Adopt the distinction found in Dots and CopilotKit OpenBot:

- **Proactive observation:** read-only monitoring of explicitly connected/authorized sources. It detects a meaningful change and tells the user; it cannot send, publish, mutate or control an account.
- **Routine/goal execution:** a durable run triggered by a schedule or event. It uses the same canonical engine and can only invoke granted capabilities under the saved policy.

A long-running responsibility should declare its goal, source/account scope, triggers, schedule, frequency/cooldown, time/resource budget, quiet hours, retention and notification policy. Each trigger should create a traceable run. An event filter may use a small fast model, but the result is only a wake/ignore decision; it does not gain action authority.

Proactive notifications should be selective. The system should deduplicate bursts, suppress non-actionable findings, learn from useful/not-useful feedback, and let the user pause one responsibility or all proactivity. Background operation must not depend on the Android UI staying open. Platform background-execution restrictions must be respected; an always-on local host or explicitly configured service may be needed for some responsibilities.

### 6.5 Studio must become an app-building environment, not only an artifact shelf

The explicit new user requirement is that a user can build small applications inside Memo, in the same broad sense as Muse creating task-specific tools.

The intended flow is:

1. The user describes the desired app in Talk, in ordinary language.
2. Memo determines the app's purpose, data, interactions, and definition of done; it asks only for material missing details.
3. The shared engine creates a versioned app project in an isolated builder workspace.
4. The builder creates the interface, application logic and local data structure, then runs tests/build checks.
5. Studio opens a live, interactive preview/runtime inside Memo. A code listing or screenshot alone does not count.
6. The user can test it, provide feedback in conversation and ask for changes.
7. Each revision has a version, source snapshot, data/schema version, test/verification result and provenance.
8. The app can persist local user data under a clear retention/export policy.
9. Any network connector, file access, Android capability, external service, publication or sharing is declared in an app permission manifest and granted through the same Memo capability/policy system.
10. External deployment or publication is a separate approval-bound action.

**Security requirements for generated apps**

- Run generated code in a sandboxed app runtime/origin, not in Memo's privileged process.
- The generated app cannot read Memo's vault, provider credentials, other project files or other apps' data by default.
- All privileged functions are exposed through narrow typed capability calls, with user-visible permissions and actual adapter checks.
- No unrestricted network access by default.
- Build/test failures remain visible; an app cannot be labelled ready just because code was generated.
- App state and source versions must be recoverable independently from chat transcript compaction.
- A generated app is an artifact and a runtime instance, not a new competing workflow engine.

This is an extension of Studio, not a fifth primary surface, not an unrestricted code interpreter and not an independent agent architecture. The target technology for the embedded app sandbox is intentionally undecided.

### 6.6 Interaction and observability

The systems studied reinforce Memo's Talk/Live/Work/Studio split:

- **Talk** remains the one place to state outcomes, steer a running task or ask a follow-up.
- **Live** shows the actual running computer/device, current step, action timeline, approvals, errors, pause/takeover and evidence. It should not be a decorative progress dashboard.
- **Work** remains the durable source of truth for goals, tasks, people, sources, evidence, decisions, runs and relationships.
- **Studio** holds editable artifacts and runnable mini-apps with version history.

For multiple concurrent responsibilities, the conversation is not the task queue. Each task needs an independent run identity and state. A message sent while a run is active should either steer that run at a safe checkpoint or queue as a new task; it must not corrupt or silently replace the active run. The activity feed should group events by task and surface only meaningful changes, rather than forcing endless scrolling through raw tool output.

The user must always be able to inspect what the model is doing, redirect it, approve a specific action, take over a computer, pause or stop. A human takeover must first relinquish model control of that same computer.

## 7. Recommended integration: what to adopt, adapt and reject

### Adopt as core design lessons

| Lesson | Source | Memo integration |
|---|---|---|
| Separate untrusted agent runtime from security-critical host services | Muse | Runtime/policy/credential boundaries; no model-owned secrets or authority |
| Central egress and connector authorization, not only tool-call gating | Muse, Grok Bot | Policy gateway and scoped credential broker |
| Narrow approvals bound to action, destination and context | Muse, Dots, Grok Bot | Strengthen existing exact-envelope approval design |
| Dedicated persistent computer/workspace with fail-closed routing | Muse, Grok Bot, Ashhart OpenBOT | Runtime Supervisor with persistent workspace and task isolation |
| Local-first replaceable model/harness backends | Ashhart OpenBOT, Jccrump OpenBot | Provider/runtime adapters and local Model Manager |
| Model capability metadata and context-aware compaction | Jccrump OpenBot | Runtime-derived model manifest and context manager |
| Long-running goals, routines and separate read-only proactivity | Dots, CopilotKit OpenBot | Durable responsibility scheduler and observer |
| User-visible activity, live screen, human takeover and task queue | Dots, Grok Bot, Ashhart OpenBOT | Live control plane with inspectable timeline |
| Build missing tools/apps in an owned workspace | Muse | Studio app builder and isolated mini-app runtime |
| Clear primitives for conversation, routine, memory, skill, app, computer, approval and activity | CopilotKit OpenBot | Use as a product-model checklist, not a mandatory navigation map |

### Adapt carefully

- **One computer per agent vs one computer per user:** Memo should probably have a persistent personal environment plus scoped project/task workspaces. A dedicated microVM per every specialist agent may be wasteful; a single unbounded shared computer is too permissive. High-risk/untrusted tasks can receive stronger isolated computers.
- **Multi-agent collaboration:** add only when tasks benefit from parallelism or specialist expertise. The user should not have to manage a roster to get basic work done.
- **Independent review model:** useful as a second check, never the source of permission. Deterministic rules and credential boundaries remain authoritative.
- **CLI-based agent harnesses:** useful as optional adapters. Memo must retain a single run journal/approval policy, and must know when the CLI owns its own tool loop to prevent double execution.
- **Local embeddings and semantic memory:** useful, but they must retain source provenance and be honest about retrieval quality. A cheap deterministic/hash vector is not equivalent to a trained semantic embedding.
- **MicroVM technology:** choose by actual host platform and security requirements, not because one competitor uses Firecracker or Apple's Virtualization.framework.

### Reject as design shortcuts

- Copying a competitor's source code or treating its architecture as a complete implementation spec.
- Treating a strong model, second model or elaborate system prompt as a substitute for deterministic security enforcement.
- Giving the model raw OAuth/API credentials or broad filesystem/network access.
- A browser-only agent or a product that requires a paid frontier API for every reasoning step.
- A single giant transcript as the task database and memory store.
- A new standalone app/screen/orchestrator for every example or product domain.
- Registering capabilities that are not backed by a real adapter and observable result.
- Silent cloud fallback when local inference is too weak or unavailable.
- Unrestricted generated code with access to Memo's privileged application context.
- Unbounded background polling/notification or hidden always-on control.

## 8. Proposed target architecture at a glance

```text
                Android Memo surfaces (Talk / Live / Work / Studio)
                                  |
                     Intent + context manifest
                                  |
                 Durable orchestration / run controller
                 - run IDs, budgets, state, queue/steer
                 - plan proposal, validation, re-plan
                 - journal, cancellation, recovery
                                  |
          +-----------------------+-----------------------+
          |                       |                       |
    Model Manager          Capability Registry       Memory / Work
    - on-device             - schemas/readiness       - facts/preferences
    - local host            - runtime ownership      - goals/tasks
    - permitted remote      - side effects/risk       - skills/procedures
    - model profiling       - postconditions          - sources/evidence
          |                       |
    Inference runtime              Capability/Policy Gateway
    (not the computer)             - authorization
          |                       - exact approval envelopes
    Model output/proposals         - credential broker
                                  - network egress rules
                                  - audit
                                           |
                                    Runtime Supervisor
                                  - browser computer
                                  - project/code workspace
                                  - Android app runtime
                                  - mini-app sandbox
                                  - optional isolated VM
                                           |
                              Observe -> verify -> persist
                                           |
                       Work graph / artifacts / activity feed
```

This is a responsibility map, not a final deployment diagram. The host OS, local inference server, sandbox implementation, persistence details and embedded app technology remain to be selected after a hardware/runtime feasibility spike.

## 9. Order of work recommended by this research

Do not implement every row at once. The work should prove the smallest connected vertical slices.

| Order | Work package | Why it comes here | Proof required |
|---|---|---|---|
| 0 | Product/runtime decision and hardware feasibility | The computer and model host depend on target OS, available memory and virtualization | Tested device/host inventory and explicit local-only routing rules |
| 1 | Model Manager contract and runtime adapter | Larger local models need to be selected and supervised rather than guessed at | Two local model runtimes with truthful capability/readiness/resource profiles; no silent remote fallback |
| 2 | Application-owned execution host and capability registry | Current engine is real but adapter/composition coverage is narrow | One Talk run that uses the same engine across workspace, browser and a new runtime adapter with persisted evidence and independent postcondition checks |
| 3 | Runtime Supervisor and trust gateway | Browser, shell and generated code need an actual computer with host/credential separation | A task can inspect a dedicated workspace/browser, request user takeover, and cannot access host secrets or ungranted paths |
| 4 | Studio mini-app vertical slice | This is an explicit new user requirement and validates model + computer + artifact + runtime | Talk creates a small working app; Studio runs it interactively; the app persists local data; scoped permissions and source/version evidence are visible |
| 5 | Durable goals, routines and read-only proactivity | This makes the environment useful between conversations | One read-only event watcher raises a useful finding; one user-approved routine creates a traceable run; user can pause/stop |
| 6 | Cross-runtime recovery and concurrent responsibilities | Only after the vertical slice is reliable | Interruption/restart/takeover/steering/queue tests with no blind replay of uncertain side effects |

The first engineering proof should not be a broad multi-agent demo. It should prove one real task can move through the whole chain: local model selected by actual capability, isolated environment, actual operation, result verification, saved evidence and user-visible control. The mini-app slice is then the strongest test that the environment can build a tool to solve a problem rather than merely call existing tools.

## 10. Explicit boundaries and open questions

### Already decided by the user / existing Memo contract

- Memo remains the personal AI operating agent with the current Android-first product contract.
- Local-first intelligence and user-owned data are foundational; frontier services are optional and transparent.
- Talk is the outcome-first entry point.
- One shared execution engine/lifecycle and dispatcher; deterministic policy owns authority.
- Actual result verification, persistence and user control are non-negotiable.
- Small interactive apps should be creatable and runnable inside Memo.
- Competitor lessons should inform original architecture; code copying is not the goal.
- Product identities must remain distinct; this research is written to Memo first.

### Not decided by this document

- Whether a separate Windows/Linux desktop companion or local host becomes part of the product, and which host OS is primary.
- Which local model families, sizes, quantizations and inference engines should be supported first.
- The concrete VM/container/isolation technology per supported OS.
- The app sandbox technology and whether mini-apps are web-only initially.
- Whether remote inference is enabled at all for a given device/workspace, and which provider(s) are acceptable.
- Whether specialist agents become persistent user-created entities or remain internal task workers.
- Whether Memo exposes any app marketplace, sharing or external deployment capability.

These need explicit product/hardware decisions. Do not convert a proposed diagram or recommendation into an approved product decision without the user's adoption.

## 11. Sources and repository evidence

### Official product/engineering sources

- Meta, [Introducing Muse](https://about.fb.com/news/2026/09/introducing-muse-personal-ai-agent/).
- Meta, [How We Designed Muse](https://muse.ai/blog/how-we-designed-muse).
- Meta, [How We Built Safety Into Muse](https://muse.ai/blog/security-and-safety-for-ai-agents-our-approach-with-muse).
- OpenAI, [Introducing dots](https://openai.com/index/introducing-dots/), 29 September 2026.
- OpenAI, [Bringing dots to more people in ChatGPT](https://openai.com/index/bringing-dots-to-more-people-in-chatgpt/), 2 December 2026.
- OpenAI, [Dots for Business](https://openai.com/business/dots/).
- Grok Bot, [Teams and enterprises](https://docs.grok.com/grok-bot/teams-and-enterprises).
- Grok Bot, [Security overview](https://docs.grok.com/grok-bot/security).

### Public source repositories inspected

- [Ashhart/OpenBOT](https://github.com/ashhart/OpenBOT) — MIT; inspected README, package metadata, agent loop, approval gate, tool layer, VM contract and Apple VM supervisor. Main commit reviewed: `b544cb743986193fdc3d234ae66c8e44ef68fc00`.
- [Jccrump/openbot](https://github.com/jccrump/openbot) — inspected README, gateway, provider/model capability code, decision model, approval broker, SQLite store, compaction and sandbox contracts. Main commit reviewed: `f0aa85c3bd0d2335f41681effa9dbe7b21e45a2c`.
- [CopilotKit/OpenBot](https://github.com/CopilotKit/OpenBot) — inspected architecture, How OpenBot works, routines/proactivity, coworkers, approvals and licence separation. Main commit reviewed: `37be244b77b7a09d6d751e041b3d7ac1608c4212`.
- [Nightly Labs openbot](https://github.com/nightly-labs/openbot) — repository identity/license checked; PolyForm Noncommercial 1.0.0.

### Memo source of truth inspected

- [Memo Product Contract](../MEMO_PRODUCT_CONTRACT.md)
- [Memo AI Execution Invariants](../AI_EXECUTION_INVARIANTS.md)
- [Development Governance](../../DEVELOPMENT_GOVERNANCE.md)
- [Repository constraints](../../AGENTS.md)
- [2 December Product Coherence Audit](../audits/2026-12-02-product-coherence-audit.md)
- [Requirement Traceability](../REQUIREMENT_TRACEABILITY.md)
- [User Input Ledger](../USER_INPUT_LEDGER.md)
- [Decision Log](../DECISION_LOG.md)

**Research boundary:** no competitor source code was copied into Memo. No Memo implementation files were changed as part of this research work package.
