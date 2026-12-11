# Product identity boundaries — cross-project context

**Updated:** 11 December 2026  
**Purpose:** Preserve the distinct product identity of the user's projects while Memo is used as the current research/architecture home. This is a context index, not a merger proposal and not a substitute for each project's own product contract.

## Governing rule

A common technical capability does not make two products the same product.

An agent, local model, browser, mini-app builder, notification system or automation runtime may eventually be reusable infrastructure. That does not authorize Memo to absorb another project's purpose, turn an example from another project into Memo's primary domain, or reshape another product into a generic AI-agent interface.

**Only Memo is being updated in this work package. No other repository was changed.** This file records the product distinctions currently known from the user's own direction so they are not lost when work moves between projects.

## Product map

| Project | Product identity / purpose | Explicit boundary |
|---|---|---|
| **Memo** | A personal AI operating agent, currently specified as Android-first. It understands an outcome, selects permitted intelligence and real capabilities, operates across the user's information, browser and Android apps, verifies results, preserves context/evidence and keeps the user in control. Studio should also let the user build and run small interactive apps inside Memo. | Not a CRM clone, generic browser, app launcher, disconnected dashboard collection or outbound-sales product. Do not turn another project's use case into Memo's identity. |
| **Trader** | An intermediary/matching business: find someone selling something, find someone who wants to buy it, structure the messy information, connect the two sides and create value through the match/commission. | Not a conventional CRM with only fixed fields, and not a generic lead-generation/outbound tool. The value is in turning unstructured signals and relationships into useful matches and transactions. The product name direction should not be “Nexus”; the user explicitly rejected that. |
| **BusyBee** | A driver command centre: combines ride-hailing offer context, route/navigation intelligence, places, driver-relevant information and trip actions into one practical operating view. | Not another map clone. A map is one component; the product must manage the driver's work and context across offers, trips, destinations and navigation. |
| **QRKey** | A local social platform — described by the user as “LinkedIn for local”. The intent is a local discovery/connection/community network. | Not merely a QR-code utility or “another QR app”. QR functionality must not replace the local social-platform identity. |
| **EBO / Juicer prototype** | A focused GTM/work mirror for one business: a polished feed reflecting tracked, keyword, recommended and interaction activity from external systems, with prepared actions that the user confirms in the original context. This is a prototype/product direction, not a general-purpose personal agent. | Not Memo, not a hidden automation layer, and not automatically a multi-tenant SaaS. Its mirror/external-tool relationship and user-confirmed action model are part of its identity. |
| **VaultOS** | Local content rescue and continuity: capture, preserve, retrieve, recover, connect and add intelligence to locally held content. | Not just a generic file browser or cloud-storage clone. The emphasis is on preserving and recovering valuable content. |
| **Locco** | An observer that captures meaningful details about events and what happened. | Not merely a binary opened/left tracker; meaningful event details matter. |
| **PocketForge** | A project name present in the portfolio, but a sufficiently precise product contract is not established in the current context available for this index. | Do not invent a product definition or transfer another project's purpose into it. Update only when the user states/approves the identity. |
| **MOSAIC** | A cleanup/reconciliation project name present in the portfolio. | No broader product identity is inferred here. Do not turn a cleanup effort into a new product without user direction. |

## How projects may share infrastructure without merging

The following may be reusable technical primitives, subject to each project's own security and product requirements:

- model/provider adapters and local inference hosting;
- isolated browser/computer runtimes;
- capability schemas, tool adapters and permission enforcement;
- audit/event journaling and artifact versioning;
- app/mini-app runtimes;
- task scheduling and notification delivery;
- connectors and credential brokers.

Reuse means a component can be adapted behind a project-specific boundary. It does **not** mean sharing every database, user interface, memory store, agent persona, roadmap or product requirement.

For example, Memo's model manager may eventually use local inference and a controlled browser. BusyBee may use a navigation runtime. Trader may use entity matching and graph-like relationship data. These are not reasons to build BusyBee or Trader as screens inside Memo, or to make Memo a driver or brokerage product.

## Authority and maintenance

1. A project's latest explicit user direction and that repository's product contract remain authoritative.
2. This file is a cross-project reminder. It must not override a more specific product contract.
3. Preserve the user's distinctions verbatim when useful; label all interpretation as interpretation.
4. Unknown product identity stays unknown. Ask only when a future project task genuinely requires resolving it.
5. When the user corrects a product definition, append the correction and update this map without deleting the old wording/history.
6. Do not update another repository merely because its identity is mentioned here. That requires an explicit task for that repository.

## Current-session scope

This session performs research and product/architecture documentation for Memo only. It does not merge Trader, BusyBee, QRKey, EBO/Juicer, VaultOS or Locco into Memo and does not change their repositories.
