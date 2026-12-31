using System;

namespace SignalTrap.Core
{
    /// <summary>
    /// Pure deterministic AI state transitions and exit ramp generation for Signal Trap.
    /// Zero allocations on the hot path.
    /// </summary>
    public static class SignalTrapAiEngine
    {
        private static readonly string[] BlockLines =
        {
            "NOPE! MY LANE!",
            "OH NO YOU DON'T!",
            "NICE BLINKER!",
            "NOT TODAY!",
            "WAIT YOUR TURN!"
        };

        private static readonly string[] BaitLines =
        {
            "WAIT—WHAT?!",
            "HEY, FAKEOUT!",
            "OH, COME ON!",
            "WHOA, TOO FAST!"
        };

        private static readonly string[] ExitNames =
        {
            "MIDTOWN RAMP",
            "BAYSIDE BLVD",
            "OAKRIDGE AVE",
            "HARBOR LOOP",
            "SUNSET PKWY",
            "PINEHURST RD",
            "APEX JUNCTION",
            "PACIFIC EXIT"
        };

        private static readonly int[] ExitNumbers = { 47, 18, 24, 31, 42, 12, 55, 68, 77, 84 };

        public static string PickBlockLine(int vehicleId, bool isRival = false)
        {
            if (isRival) return BlockLines[0];
            int idx = (int)(Math.Abs((long)vehicleId) % BlockLines.Length);
            return BlockLines[idx];
        }

        public static string PickBaitLine(int vehicleId)
        {
            int idx = (int)(Math.Abs((long)vehicleId) % BaitLines.Length);
            return BaitLines[idx];
        }

        /// <summary>
        /// Pure deterministic speed-match calculation clamped safely inside highway bounds.
        /// v_ai = clamp(v_player + offset, minSpeed, maxSpeed)
        /// </summary>
        public static float ComputeMatchedSpeed(
            float playerSpeedMph,
            float offsetMph,
            float minSpeedMph = 12f,
            float maxSpeedMph = 175f) =>
            Math.Clamp(playerSpeedMph + offsetMph, minSpeedMph, maxSpeedMph);

        /// <summary>
        /// Pure step for a single same-way TrafficCar under Signal Trap rules.
        /// </summary>
        public static TrafficCar StepTrafficCar(
            TrafficCar car,
            float dt,
            float playerX,
            float playerZ,
            float playerSpeedMph,
            bool playerBraking,
            SignalDirection playerSignal,
            bool signalJustCancelled,
            SignalTrapConfig config,
            Action<TrafficCar> onEngaged = null,
            Action<TrafficCar> onBaited = null)
        {
            TrafficCar next = StepTrafficCarCore(
                car,
                dt,
                playerX,
                playerZ,
                playerSpeedMph,
                playerBraking,
                playerSignal,
                signalJustCancelled,
                config,
                out bool engaged,
                out bool baited);

            if (engaged) onEngaged?.Invoke(next);
            if (baited) onBaited?.Invoke(next);
            return next;
        }

        /// <summary>
        /// Zero-closure internal core step returning state transition flags via out parameters.
        /// </summary>
        internal static TrafficCar StepTrafficCarCore(
            TrafficCar car,
            float dt,
            float playerX,
            float playerZ,
            float playerSpeedMph,
            bool playerBraking,
            SignalDirection playerSignal,
            bool signalJustCancelled,
            SignalTrapConfig config,
            out bool engaged,
            out bool baited)
        {
            engaged = false;
            baited = false;

            if (car.Oncoming
                || car.Kind == TrafficKind.Bicycle
                || car.Kind == TrafficKind.EBike
                || car.Kind == TrafficKind.HeavyTruck)
            {
                return car;
            }

            if (car.AiState == PettyAiState.Wrecked)
            {
                float driftDir = car.X >= 0f ? 0.55f : -0.55f;
                return car.With(
                    speed: MathF.Max(0f, car.Speed - 65f * dt),
                    x: Math.Clamp(car.X + driftDir * dt, -1.18f, 1.18f));
            }

            float dz = car.Z - playerZ;
            float dx = car.X - playerX;
            bool inTargetLane = playerSignal switch
            {
                SignalDirection.Left => dx < -0.06f && dx > -0.92f,
                SignalDirection.Right => dx > 0.06f && dx < 0.92f,
                _ => false
            };
            bool withinTrigger = MathF.Abs(dz) <= config.SignalTriggerRangeM;

            switch (car.AiState)
            {
                case PettyAiState.Cruising:
                    if (playerSignal != SignalDirection.None && inTargetLane && withinTrigger && playerSpeedMph > 14f)
                    {
                        SignalDirection bDir = dx > 0f ? SignalDirection.Left : SignalDirection.Right;
                        if (car.ReactionDelay <= 0.01f)
                        {
                            engaged = true;
                            return car.With(
                                aiState: PettyAiState.SpeedMatchBlock,
                                pettyTimer: 4.6f,
                                targetOffsetZ: Math.Clamp(dz, -2.5f, 4.5f),
                                pettyEngagedOnce: true,
                                blinkerDir: bDir);
                        }

                        return car.With(
                            aiState: PettyAiState.SignalTriggered,
                            pettyTimer: Math.Clamp(car.ReactionDelay, config.MinReactionDelaySec, config.MaxReactionDelaySec),
                            targetOffsetZ: Math.Clamp(dz, -2.5f, 4.5f),
                            blinkerDir: bDir);
                    }
                    return car.With(blinkerDir: SignalDirection.None);

                case PettyAiState.SignalTriggered:
                    if (playerSignal == SignalDirection.None || !inTargetLane)
                    {
                        return car.With(
                            aiState: PettyAiState.Cruising,
                            pettyTimer: 0f,
                            blinkerDir: SignalDirection.None);
                    }
                    else
                    {
                        float leftDelay = car.PettyTimer - dt;
                        if (leftDelay <= 0f)
                        {
                            engaged = true;
                            return car.With(
                                aiState: PettyAiState.SpeedMatchBlock,
                                pettyTimer: 4.6f,
                                pettyEngagedOnce: true,
                                blinkerDir: dx > 0f ? SignalDirection.Left : SignalDirection.Right);
                        }
                        return car.With(pettyTimer: leftDelay);
                    }

                case PettyAiState.SpeedMatchBlock:
                {
                    float speedGap = MathF.Abs(playerSpeedMph - car.Speed);
                    float reactionLagLeft;
                    if (playerBraking && car.ReactionDelay > 0f)
                    {
                        reactionLagLeft = MathF.Max(0f, car.ReactionDelay - dt);
                    }
                    else if (!playerBraking)
                    {
                        reactionLagLeft = 0.30f;
                    }
                    else
                    {
                        reactionLagLeft = 0f;
                    }

                    bool playerBaited = signalJustCancelled
                        || playerSignal == SignalDirection.None
                        || !inTargetLane
                        || (playerBraking && speedGap >= config.BaitSpeedDeltaMph)
                        || (playerSpeedMph >= 20f && speedGap >= config.BaitSpeedDeltaMph + 12f);

                    if (playerBaited)
                    {
                        float overshootDir = (playerBraking || playerSpeedMph < car.Speed) ? 1f : -1f;
                        float baitedSpeed = Math.Clamp(car.Speed + overshootDir * 24f, 22f, 182f);
                        baited = true;
                        return car.With(
                            aiState: PettyAiState.Baited,
                            speed: baitedSpeed,
                            pettyTimer: 2.0f,
                            blinkerDir: SignalDirection.None);
                    }

                    // Mirror player velocity + tight longitudinal lock (2m..4.1m door-to-door overlap),
                    // holding pre-brake speed during the 0.30s reaction lag so brake-checks bait cleanly.
                    float holdOffset = Math.Clamp(car.TargetOffsetZ, 2.0f, 4.1f);
                    float dzError = Math.Clamp(holdOffset - dz, -12f, 12f);
                    float matched = ComputeMatchedSpeed(playerSpeedMph, dzError * 2.4f);
                    float nextSpeed = (playerBraking && reactionLagLeft > 0f)
                        ? car.Speed
                        : car.Speed + (matched - car.Speed) * MathF.Min(1f, dt * 11.5f);

                    float idealBlockX = Math.Clamp(playerX + playerSignal.LaneSign() * 0.43f, -0.67f, 0.67f);
                    float nextX = car.X + (idealBlockX - car.X) * MathF.Min(1f, dt * 3.2f);
                    float rem = car.PettyTimer - dt;

                    if (rem <= 0f || MathF.Abs(dz) > config.SignalTriggerRangeM + 16f)
                    {
                        return car.With(
                            aiState: PettyAiState.Cruising,
                            pettyTimer: 0f,
                            blinkerDir: SignalDirection.None);
                    }

                    return car.With(
                        x: nextX,
                        speed: nextSpeed,
                        pettyTimer: rem,
                        reactionDelay: reactionLagLeft);
                }

                case PettyAiState.Baited:
                {
                    float rem = car.PettyTimer - dt;
                    float settleTarget = car.Kind == TrafficKind.HeavyTruck ? 46f : 58f;
                    float nextSpeed = car.Speed + (settleTarget - car.Speed) * MathF.Min(1f, dt * 1.8f);
                    if (rem <= 0f)
                    {
                        return car.With(
                            aiState: PettyAiState.Cruising,
                            speed: nextSpeed,
                            pettyTimer: 0f,
                            blinkerDir: SignalDirection.None);
                    }
                    return car.With(speed: nextSpeed, pettyTimer: rem);
                }

                case PettyAiState.Wrecked:
                default:
                    return car;
            }
        }

        /// <summary>
        /// Generates the next highway exit objective while avoiding Start/Finish lap archways.
        /// Accepts an optional Random instance for deterministic tests.
        /// </summary>
        private static readonly object FallbackRngLock = new object();
        private static readonly Random FallbackRng = new Random();

        private static float NextFallbackDouble()
        {
            lock (FallbackRngLock)
            {
                return (float)FallbackRng.NextDouble();
            }
        }

        public static ExitObjective BuildNextExit(
            float currentZ,
            float trackLength,
            bool isLeftHandTraffic,
            int sequenceIdx,
            SignalTrapConfig? config = null,
            Random rng = null)
        {
            _ = trackLength;
            SignalTrapConfig cfg = config ?? SignalTrapConfig.Default;
            float rollSpacing = rng != null ? (float)rng.NextDouble() : NextFallbackDouble();

            float spacing = cfg.ExitIntervalMinM
                + rollSpacing * (cfg.ExitIntervalMaxM - cfg.ExitIntervalMinM);
            float exitZ = currentZ + spacing;

            // Avoid placing a bypass exit directly over a Start/Finish lap archway
            const float lapLen = HighwayConstants.LapLengthM;
            if (lapLen > 300f)
            {
                float modLap = exitZ % lapLen;
                if (modLap < 0f) modLap += lapLen;
                if (modLap < 140f)
                {
                    exitZ += 140f - modLap;
                }
                else if (modLap > lapLen - 150f)
                {
                    exitZ += (lapLen - modLap) + 145f;
                }
            }

            bool isRight = !isLeftHandTraffic;
            int nameIdx = sequenceIdx == 0 ? 0 : (int)(Math.Abs((long)sequenceIdx * 3 + 1) % ExitNames.Length);
            int numIdx = sequenceIdx == 0 ? 0 : (int)(Math.Abs((long)sequenceIdx * 2 + 3) % ExitNumbers.Length);

            return new ExitObjective(
                exitNumber: ExitNumbers[numIdx],
                exitName: ExitNames[nameIdx],
                exitLaneIndex: isRight ? 1 : 0,
                startZ: MathF.Max(currentZ, exitZ - 520f),
                exitZ: exitZ,
                isRightSide: isRight);
        }
    }
}
