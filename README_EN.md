# Create: Linked Drains

**Minecraft 1.21.1 · NeoForge · Create 6.0.10+ · MIT**

[中文](README.md)

## Summary

Create: Linked Drains is a small Create addon for Minecraft 1.21.1. Wrench-link adjacent Item Drains and the group behaves as a single fluid container — shared capacity, a continuous fluid surface, connected textures and one goggle readout.

## Introduction

**Create: Linked Drains** is an addon for Create. It lets vanilla Item Drains link to each other like machines: once adjacent drains are connected with a wrench, they share a single fluid container, and their fluid surface, connected textures and goggle readouts are all handled per group.

## Features

- **Wrench linking** — Right-click a drain's block edge with a wrench to connect it to an adjacent drain (or disconnect it); the connection is saved with the block.
- **Shared fluid container** — Drains in the same group act as one container: total capacity is the sum of the members, and filling, draining and item emptying are balanced across the group.
- **Continuous fluid surface** — The fluid surface is rendered seamlessly across linked drains, with no gap where the shared wall was opened.
- **Connected textures** — The top frame, bottom, side seams and the 3×3 top mesh react to which neighbours are linked, forming a continuous surface.
- **Connected inner well** — Inner well walls and the well floor open up toward linked neighbours, using the same connected-texture set.
- **Goggle info** — Create goggles report the group's total fluid amount and capacity.

## Requirements

| Item | Version |
| --- | --- |
| Minecraft | 1.21.1 |
| NeoForge | 21.1.248 or newer |
| Create | 6.0.10 or newer |

## Repository

<https://github.com/YunXianLI338/Create-Linked-Drains>

## License

Released under the **MIT License**, by **YunXian_LI**. See [LICENSE](LICENSE) for the full text.
