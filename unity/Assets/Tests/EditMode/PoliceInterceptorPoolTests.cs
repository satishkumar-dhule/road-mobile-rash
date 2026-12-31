using System;
using System.Collections.Generic;
using NUnit.Framework;
using SignalTrap.Core;

namespace SignalTrap.Tests.EditMode
{
    [TestFixture]
    public sealed class PoliceInterceptorPoolTests
    {
        private const float Eps = 1e-4f;

        [Test]
        public void Constructor_DefaultsToCapacityThreeAndResetClearsState()
        {
            PoliceInterceptorPool pool = new PoliceInterceptorPool();
            Assert.AreEqual(HighwayConstants.PolicePoolCapacity, pool.Capacity);
            Assert.AreEqual(3, pool.Capacity);
            Assert.AreEqual(0, pool.ActiveCount);
            Assert.Throws<ArgumentOutOfRangeException>(() => new PoliceInterceptorPool(0));

            // Spawn one unit then reset
            pool.StepAll(0.05f, heatLevel: 1, 0f, 100f, 80f, false, 0f);
            Assert.AreEqual(1, pool.ActiveCount);

            pool.ResetForRace();
            Assert.AreEqual(0, pool.ActiveCount);
            Assert.AreEqual(0, pool.CurrentList.Count);
        }

        [Test]
        public void StepAll_HeatZero_SpawnsNothing()
        {
            PoliceInterceptorPool pool = new PoliceInterceptorPool();
            (bool anyCapture, float closest) = pool.StepAll(0.05f, heatLevel: 0, 0f, 0f, 60f, false, 0f);

            Assert.IsFalse(anyCapture);
            Assert.AreEqual(999f, closest, Eps);
            Assert.AreEqual(0, pool.ActiveCount);
        }

        [Test]
        public void StepAll_HeatOneToThreeEscalation_CapsAtPoolCapacity()
        {
            PoliceInterceptorPool pool = new PoliceInterceptorPool();
            float playerZ = 0f;

            // Heat 1 spawns 1 cruiser immediately and holds at 1
            for (int i = 0; i < 60; i++)
            {
                playerZ += 80f * HighwayConstants.MphToMs * 0.05f;
                pool.StepAll(0.05f, heatLevel: 1, 0f, playerZ, 80f, false, 0f);
            }
            Assert.AreEqual(1, pool.ActiveCount);

            // Heat 2 escalates to 2 cruisers after respawn cooldown
            for (int i = 0; i < 60; i++)
            {
                playerZ += 80f * HighwayConstants.MphToMs * 0.05f;
                pool.StepAll(0.05f, heatLevel: 2, 0f, playerZ, 80f, false, 0f);
            }
            Assert.AreEqual(2, pool.ActiveCount);

            // Heat 5 still caps at pool capacity (3)
            for (int i = 0; i < 80; i++)
            {
                playerZ += 80f * HighwayConstants.MphToMs * 0.05f;
                pool.StepAll(0.05f, heatLevel: 5, 0f, playerZ, 80f, false, 0f);
            }
            Assert.AreEqual(3, pool.ActiveCount);
            Assert.LessOrEqual(pool.ActiveCount, pool.Capacity);
        }

        [Test]
        public void StepAll_InterceptClosesToFlankAndBoxAndEntersCaptureRange()
        {
            PoliceInterceptorPool pool = new PoliceInterceptorPool();
            float playerZ = 0f;
            bool enteredFlankAndBox = false;
            bool enteredCapture = false;
            float minDist = 999f;

            // Keep player cruising steadily so rubber-banding interceptor closes inside 7m
            for (int i = 0; i < 240; i++)
            {
                playerZ += 50f * HighwayConstants.MphToMs * 0.05f;
                (bool anyCapture, float closest) = pool.StepAll(0.05f, heatLevel: 1, -0.22f, playerZ, 50f, false, 0f);
                if (closest < minDist) minDist = closest;
                if (anyCapture) enteredCapture = true;

                for (int u = 0; u < pool.CurrentList.Count; u++)
                {
                    if (pool.CurrentList[u].State == PolicePursuitState.FlankAndBox)
                    {
                        enteredFlankAndBox = true;
                    }
                }
            }

            Assert.IsTrue(enteredFlankAndBox, "Interceptor should transition from Intercept to FlankAndBox");
            Assert.IsTrue(enteredCapture, $"Interceptor should close inside {HighwayConstants.PoliceBustRangeM}m (minDist={minDist})");
            Assert.Less(minDist, HighwayConstants.PoliceBustRangeM);
        }

        [Test]
        public void StepAll_NitroRamWrecksInterceptorAndFiresTakedown()
        {
            PoliceInterceptorPool pool = new PoliceInterceptorPool();
            float playerZ = 0f;
            int takedowns = 0;
            bool sawWrecked = false;

            // Close gap with a slow-cruising player, then activate Nitro once close and steer into the cruiser
            for (int i = 0; i < 220; i++)
            {
                playerZ += 50f * HighwayConstants.MphToMs * 0.05f;
                bool close = pool.ActiveCount > 0 && System.Math.Abs(pool.CurrentList[0].Z - playerZ) < 10f;
                float steerX = close ? pool.CurrentList[0].X : -0.65f;

                pool.StepAll(
                    0.05f,
                    heatLevel: 1,
                    playerX: steerX,
                    playerZ: playerZ,
                    playerSpeedMph: 50f,
                    playerNitro: close,
                    playerLateralVel: 0f,
                    onTakedown: u =>
                    {
                        takedowns++;
                        Assert.AreEqual(PolicePursuitState.Wrecked, u.State);
                        Assert.AreEqual(0f, u.Hp, Eps);
                    });

                for (int u = 0; u < pool.CurrentList.Count; u++)
                {
                    if (pool.CurrentList[u].State == PolicePursuitState.Wrecked)
                    {
                        sawWrecked = true;
                    }
                }
                if (takedowns > 0) break;
            }

            Assert.GreaterOrEqual(takedowns, 1);
            Assert.IsTrue(sawWrecked);

            // EvadeActiveUnits and ForceClearNonWrecked must preserve wrecked cruiser
            Assert.AreEqual(0, pool.EvadeActiveUnits());
            Assert.AreEqual(1, pool.ActiveCount);
            pool.ForceClearNonWrecked();
            Assert.AreEqual(1, pool.ActiveCount);
        }

        [Test]
        public void EvadeActiveUnits_ForceClearNonWrecked_AndHeatDropClearActiveUnits()
        {
            PoliceInterceptorPool pool = new PoliceInterceptorPool();
            float playerZ = 0f;
            for (int i = 0; i < 60; i++)
            {
                playerZ += 70f * HighwayConstants.MphToMs * 0.05f;
                pool.StepAll(0.05f, heatLevel: 2, 0f, playerZ, 70f, false, 0f);
            }
            Assert.AreEqual(2, pool.ActiveCount);

            int evicted = pool.EvadeActiveUnits();
            Assert.AreEqual(2, evicted);
            Assert.AreEqual(0, pool.ActiveCount);

            // Immediately after evade, 4.5s respawn cooldown blocks instant respawn
            pool.StepAll(0.1f, heatLevel: 2, 0f, playerZ + 3f, 70f, false, 0f);
            Assert.AreEqual(0, pool.ActiveCount);

            // Wait out cooldown -> respawns
            for (int i = 0; i < 100; i++)
            {
                playerZ += 70f * HighwayConstants.MphToMs * 0.05f;
                pool.StepAll(0.05f, heatLevel: 2, 0f, playerZ, 70f, false, 0f);
            }
            Assert.GreaterOrEqual(pool.ActiveCount, 1);

            // ForceClearNonWrecked clears immediately
            pool.ForceClearNonWrecked();
            Assert.AreEqual(0, pool.ActiveCount);

            // Dropping heat to 0 triggers onEvadedAll
            pool.ResetForRace();
            pool.StepAll(0.05f, heatLevel: 1, 0f, 0f, 70f, false, 0f);
            Assert.AreEqual(1, pool.ActiveCount);
            int evadedAllCount = 0;
            pool.StepAll(0.05f, heatLevel: 0, 0f, 2f, 70f, false, 0f, onEvadedAll: () => evadedAllCount++);
            Assert.AreEqual(1, evadedAllCount);
            Assert.AreEqual(0, pool.ActiveCount);
        }

        [Test]
        public void CopySnapshot_SupportsListAndArrayAndRejectsNull()
        {
            PoliceInterceptorPool pool = new PoliceInterceptorPool();
            pool.StepAll(0.05f, heatLevel: 1, 0f, 0f, 75f, false, 0f);
            Assert.AreEqual(1, pool.ActiveCount);

            List<PoliceUnit> list = new List<PoliceUnit>();
            Assert.AreEqual(1, pool.CopySnapshot(list));
            Assert.AreEqual(pool.CurrentList[0].Id, list[0].Id);

            PoliceUnit[] arr = new PoliceUnit[3];
            Assert.AreEqual(1, pool.CopySnapshot(arr));
            Assert.AreEqual(pool.CurrentList[0].Id, arr[0].Id);

            Assert.Throws<ArgumentNullException>(() => pool.CopySnapshot((List<PoliceUnit>)null));
            Assert.Throws<ArgumentNullException>(() => pool.CopySnapshot((PoliceUnit[])null));
        }
    }
}
