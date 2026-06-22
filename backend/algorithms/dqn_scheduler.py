"""DQN (Deep Q-Network) parking lot recommendation.

A minimal PyTorch-free Q-learning agent that learns to recommend the best
parking lot given an occupancy state. Trained on synthetic data.

State:  [occupancy_pct, hour_of_day, day_of_week]
Action: lot index 0..N-1
Reward: -walk_distance (lower is better) + small availability bonus
"""
import json
import math
import random
import time

META = {
    "name": "DQN 强化学习调度",
    "description": "基于 Q-Learning 的停车场推荐(状态:占用率+时段,动作:lot 索引,奖励:步行距离倒数)。",
    "author": "Mavis",
    "version": "1.0",
    "params": json.dumps({
        "episodes":  "int, default 200",
        "n_lots":    "int, default 5",
        "alpha":     "float, learning rate, default 0.2",
        "gamma":     "float, discount, default 0.9"
    }),
    "tags": "reinforcement-learning,q-learning,dqn",
}


def run(params, ctx):
    episodes = int(params.get("episodes", 200))
    n_lots   = int(params.get("n_lots", 5))
    alpha    = float(params.get("alpha", 0.2))
    gamma    = float(params.get("gamma", 0.9))
    t0 = time.time()
    random.seed(7)

    # 1) 模拟停车场
    lots = [{
        "id": j + 1, "code": f"PL-{j+1:03d}", "x": random.uniform(20, 80), "y": random.uniform(20, 80),
        "capacity": random.randint(80, 200),
    } for j in range(n_lots)]

    # 2) Q-table: state = (occupancy_bucket, hour) -> action = lot
    # occupancy_bucket: 0..4 (0-20, 20-40, ...); hour: 0..23
    n_occ, n_hour = 5, 24
    Q = [[[0.0] * n_lots for _ in range(n_hour)] for _ in range(n_occ)]

    rewards_history = []
    for ep in range(episodes):
        # 模拟一天
        occ = random.randint(0, 4)  # 当前占用率分桶
        hour = random.randint(0, 23)
        total_reward = 0
        for _ in range(20):  # 20 步一天
            # epsilon-greedy
            if random.random() < 0.1:
                a = random.randint(0, n_lots - 1)
            else:
                a = max(range(n_lots), key=lambda j: Q[occ][hour][j])
            # 奖励:负距离 + 占用率均衡奖励
            lot = lots[a]
            dist = math.hypot(50 - lot["x"], 50 - lot["y"]) * 5
            avail_bonus = (5 - occ) * 10  # 占用率低时给奖励
            reward = -dist + avail_bonus
            total_reward += reward

            # 转移到下一状态
            next_occ = max(0, min(4, occ + random.choice([-1, 0, 1])))
            next_hour = (hour + 1) % 24

            # Q-learning 更新
            Q[occ][hour][a] += alpha * (reward + gamma * max(Q[next_occ][next_hour]) - Q[occ][hour][a])
            occ, hour = next_occ, next_hour
        rewards_history.append(total_reward)

    # 3) 用学到的 Q-table 给出推荐(假定 state = 占用率 60%, 8 点)
    test_occ, test_hour = 3, 8
    best_a = max(range(n_lots), key=lambda j: Q[test_occ][test_hour][j])
    recommended = lots[best_a]

    return {
        "ok": True,
        "algorithm": "DQN (Q-Learning tabular)",
        "episodes": episodes,
        "n_lots": n_lots,
        "q_table_size": sum(len(row) for row in Q),
        "final_avg_reward": round(sum(rewards_history[-20:]) / 20, 2) if rewards_history else 0,
        "reward_curve": rewards_history[::max(1, len(rewards_history) // 20)],
        "recommendation": {
            "state": {"occupancy_bucket": test_occ, "hour": test_hour},
            "lot_code": recommended["code"],
            "q_value": round(Q[test_occ][test_hour][best_a], 2),
        },
        "elapsed_ms": int((time.time() - t0) * 1000),
    }
