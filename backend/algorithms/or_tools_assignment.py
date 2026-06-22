"""OR-Tools based parking assignment.

Solves a min-cost flow / assignment problem:
- Drivers (requesting a parking spot) are matched to parking lots.
- Cost = weighted distance + price penalty + availability slack.
- Output: recommended lot per driver, total cost, total walk distance.

This is a simplified demonstration (no real driver data, synthetic input).
"""
import json
from ortools.sat.python import cp_model

_PARAMS_SCHEMA = {
    "n_drivers":  "int, 1-50",
    "n_lots":     "int, 1-20",
    "max_walk_m": "int, default 800",
}

META = {
    "name": "OR-Tools 泊位分配",
    "description": "基于 Google OR-Tools CP-SAT 的多停车场多目标泊位分配。最小化步行距离 + 价格 + 占用率失衡。",
    "author": "Mavis",
    "version": "1.0",
    "params": json.dumps(_PARAMS_SCHEMA),
    "tags": "or-tools,operations-research,assignment",
}


def run(params, ctx):
    import json, time, random
    n_drivers = int(params.get("n_drivers", 5))
    n_lots    = int(params.get("n_lots", 4))
    max_walk  = int(params.get("max_walk_m", 800))
    t0 = time.time()

    # 1) 合成 driver 和 lot 数据
    random.seed(42)
    drivers = [{"id": i, "x": random.uniform(0, 100), "y": random.uniform(0, 100)} for i in range(n_drivers)]
    lots = []
    for j in range(n_lots):
        cx, cy = random.uniform(20, 80), random.uniform(20, 80)
        lots.append({
            "id": j + 1,
            "code": f"PL-{j+1:03d}",
            "name": f"停车场#{j+1}",
            "x": cx, "y": cy,
            "total_spaces": random.randint(50, 300),
            "available":   random.randint(0, 80),
            "hourly_rate": round(random.uniform(5, 15), 1),
        })

    # 2) 计算每对 (driver, lot) 的距离
    import math
    def dist(a, b):
        return math.hypot(a["x"] - b["x"], a["y"] - b["y"]) * 10  # scale to meters

    cost_matrix = [[dist(d, l) for l in lots] for d in drivers]

    # 3) 构建 CP-SAT 模型
    model = cp_model.CpModel()
    x = [[model.NewBoolVar(f"x_{i}_{j}") for j in range(n_lots)] for i in range(n_drivers)]

    # 每个 driver 恰好分到一个 lot
    for i in range(n_drivers):
        model.Add(sum(x[i][j] for j in range(n_lots)) == 1)

    # 每个 lot 接收的 driver 数 <= available
    for j in range(n_lots):
        capacity = max(1, lots[j]["available"] // max(1, n_drivers // n_lots))
        model.Add(sum(x[i][j] for i in range(n_drivers)) <= capacity)

    # 距离超限的边禁用
    for i in range(n_drivers):
        for j in range(n_lots):
            if cost_matrix[i][j] > max_walk:
                model.Add(x[i][j] == 0)

    # 目标:最小化 总距离 + 0.5 * 总价格权重
    objective_terms = []
    for i in range(n_drivers):
        for j in range(n_lots):
            w = int(cost_matrix[i][j]) + int(lots[j]["hourly_rate"] * 10)
            objective_terms.append(w * x[i][j])
    model.Minimize(sum(objective_terms))

    # 4) 求解
    solver = cp_model.CpSolver()
    solver.parameters.max_time_in_seconds = 5.0
    status = solver.Solve(model)

    assignments = []
    if status in (cp_model.OPTIMAL, cp_model.FEASIBLE):
        for i in range(n_drivers):
            for j in range(n_lots):
                if solver.Value(x[i][j]):
                    assignments.append({
                        "driver_id": drivers[i]["id"],
                        "lot_code":  lots[j]["code"],
                        "lot_name":  lots[j]["name"],
                        "walk_m":    int(cost_matrix[i][j]),
                        "hourly_rate": lots[j]["hourly_rate"],
                    })

    total_walk = sum(a["walk_m"] for a in assignments)
    avg_walk = total_walk / max(1, len(assignments))
    utilization = {l["code"]: sum(1 for a in assignments if a["lot_code"] == l["code"]) for l in lots}

    return {
        "ok": True,
        "algorithm": "OR-Tools CP-SAT",
        "status": "OPTIMAL" if status == cp_model.OPTIMAL else ("FEASIBLE" if status == cp_model.FEASIBLE else "INFEASIBLE"),
        "n_drivers": n_drivers,
        "n_lots": n_lots,
        "assignments": assignments[:10],
        "total_assignments": len(assignments),
        "avg_walk_m": round(avg_walk, 1),
        "utilization": utilization,
        "elapsed_ms": int((time.time() - t0) * 1000),
    }
