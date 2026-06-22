"""Genetic Algorithm for parking route induction.

Optimizes a multi-stop route through several parking lots to minimize total
distance for a fleet of vehicles starting from different points.

Demonstration: random demand points, random candidate lots, GA evolves a
good routing + lot selection over generations.
"""
import json
import math
import random
import time

META = {
    "name": "GA 遗传算法诱导",
    "description": "遗传算法优化多车多停车场路径选择,最大化总剩余可用泊位、最小化总绕行距离。",
    "author": "Mavis",
    "version": "1.0",
    "params": json.dumps({
        "pop_size":  "int, default 30",
        "generations": "int, default 50",
        "n_vehicles":  "int, default 6"
    }),
    "tags": "genetic-algorithm,evolution,heuristic",
}


def _fitness(chromosome, vehicles, lots, dist):
    """chromosome[i] = lot index chosen for vehicle i. -1 means no assignment."""
    total_walk = 0
    total_avail = 0
    for i, v in enumerate(vehicles):
        j = chromosome[i]
        if j < 0 or j >= len(lots):
            total_walk += 5000  # penalty
            continue
        if lots[j]["available"] <= 0:
            total_walk += 3000
            continue
        d = dist[i][j]
        total_walk += d
        total_avail += 1
    return total_avail * 1000 - total_walk


def _crossover(a, b):
    point = random.randint(1, len(a) - 1)
    return a[:point] + b[point:]


def _mutate(chrom, n_lots, rate=0.1):
    return [random.randint(0, n_lots - 1) if random.random() < rate else g for g in chrom]


def run(params, ctx):
    pop_size    = int(params.get("pop_size", 30))
    generations = int(params.get("generations", 50))
    n_vehicles  = int(params.get("n_vehicles", 6))
    n_lots      = int(params.get("n_lots", 5))
    t0 = time.time()
    random.seed(2026)

    vehicles = [{"id": i, "x": random.uniform(0, 100), "y": random.uniform(0, 100)} for i in range(n_vehicles)]
    lots = [{
        "id": j + 1,
        "code": f"PL-{j+1:03d}",
        "x": random.uniform(20, 80),
        "y": random.uniform(20, 80),
        "available": random.randint(0, 60),
    } for j in range(n_lots)]

    def dist(a, b):
        return math.hypot(a["x"] - b["x"], a["y"] - b["y"]) * 10

    cost = [[dist(v, l) for l in lots] for v in vehicles]

    # 初始种群
    pop = [[random.randint(0, n_lots - 1) for _ in range(n_vehicles)] for _ in range(pop_size)]
    history = []
    best = None
    for gen in range(generations):
        scored = [(_fitness(c, vehicles, lots, cost), c) for c in pop]
        scored.sort(key=lambda t: t[0], reverse=True)
        best_score, best_chrom = scored[0]
        history.append(best_score)
        best = best_chrom[:]
        # 精英保留 + 锦标赛选择
        new_pop = [best_chrom]
        while len(new_pop) < pop_size:
            ca = random.choice(scored[:pop_size // 2])[1]
            cb = random.choice(scored[:pop_size // 2])[1]
            child = _crossover(ca, cb)
            child = _mutate(child, n_lots, 0.1)
            new_pop.append(child)
        pop = new_pop

    assignments = [{
        "vehicle_id": i,
        "lot_code":   lots[best[i]]["code"],
        "walk_m":     int(cost[i][best[i]]),
    } for i in range(n_vehicles) if 0 <= best[i] < len(lots)]

    return {
        "ok": True,
        "algorithm": "Genetic Algorithm",
        "pop_size": pop_size,
        "generations": generations,
        "best_fitness": history[-1] if history else 0,
        "fitness_history": history[::max(1, len(history) // 10)],
        "assignments": assignments,
        "elapsed_ms": int((time.time() - t0) * 1000),
    }
