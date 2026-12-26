package com.rolan.peopleplayground

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

internal class PhysicsParticle(
    var x: Float,
    var y: Float,
    val radius: Float,
    var oldX: Float = x,
    var oldY: Float = y,
    val weight: Float = 1f,
    val restitution: Float = 0.16f,
    val horizontalRetention: Float = 0.82f
)

internal data class DistanceConstraint(
    val a: PhysicsParticle,
    val b: PhysicsParticle,
    val length: Float,
    val stiffness: Float = 1f
)

internal data class Ragdoll(
    val points: List<PhysicsParticle>,
    val bones: List<Pair<PhysicsParticle, PhysicsParticle>>
)

internal data class BoxBody(val points: List<PhysicsParticle>)
internal data class Platform(val left: Float, val right: Float, val y: Float)

internal class PhysicsWorld {
    private val particles = mutableListOf<PhysicsParticle>()
    private val constraints = mutableListOf<DistanceConstraint>()

    val ragdolls = mutableListOf<Ragdoll>()
    val crates = mutableListOf<BoxBody>()
    val balls = mutableListOf<PhysicsParticle>()
    val platforms = mutableListOf<Platform>()

    private var groundY = 700f
    private var worldWidth = 1200f
    private var accumulator = 0f

    private val gravity = 1450f
    private val fixedStep = 1f / 60f
    private val solverIterations = 12

    val objectCount: Int
        get() = ragdolls.size + crates.size + balls.size + platforms.size

    fun setBounds(width: Float, floorY: Float) {
        worldWidth = max(1f, width)
        groundY = max(1f, floorY)
    }

    fun spawnRagdoll(cx: Float, cy: Float) {
        val scale = 1f
        fun p(dx: Float, dy: Float, radius: Float): PhysicsParticle {
            val item = PhysicsParticle(
                (cx + dx * scale).coerceIn(radius, max(radius, worldWidth - radius)),
                cy + dy * scale,
                radius * scale
            )
            particles += item
            return item
        }

        val head = p(0f, -72f, 15f)
        val chest = p(0f, -35f, 11f)
        val pelvis = p(0f, 3f, 12f)
        val leftElbow = p(-27f, -40f, 7f)
        val leftHand = p(-43f, -17f, 7f)
        val rightElbow = p(27f, -40f, 7f)
        val rightHand = p(43f, -17f, 7f)
        val leftKnee = p(-13f, 40f, 8f)
        val leftFoot = p(-18f, 75f, 8f)
        val rightKnee = p(13f, 40f, 8f)
        val rightFoot = p(18f, 75f, 8f)

        val bones = listOf(
            head to chest,
            chest to pelvis,
            chest to leftElbow, leftElbow to leftHand,
            chest to rightElbow, rightElbow to rightHand,
            pelvis to leftKnee, leftKnee to leftFoot,
            pelvis to rightKnee, rightKnee to rightFoot
        )

        for ((a, b) in bones) {
            constraints += DistanceConstraint(a, b, distance(a, b), 0.96f)
        }

        // Soft cross-braces keep the shoulders and hips from collapsing.
        constraints += DistanceConstraint(leftElbow, rightElbow, distance(leftElbow, rightElbow), 0.48f)
        constraints += DistanceConstraint(leftKnee, rightKnee, distance(leftKnee, rightKnee), 0.48f)
        constraints += DistanceConstraint(leftHand, rightHand, distance(leftHand, rightHand), 0.12f)

        ragdolls += Ragdoll(
            listOf(
                head, chest, pelvis, leftElbow, leftHand, rightElbow, rightHand,
                leftKnee, leftFoot, rightKnee, rightFoot
            ),
            bones
        )
    }

    fun spawnBall(x: Float, y: Float) {
        val radius = 22f
        val ball = PhysicsParticle(
            x.coerceIn(radius, max(radius, worldWidth - radius)),
            y,
            radius,
            weight = 0.58f,
            restitution = 0.42f,
            horizontalRetention = 0.97f
        )
        particles += ball
        balls += ball
    }

    fun spawnCrate(x: Float, y: Float) {
        val half = 27f
        val a = PhysicsParticle(x - half, y - half, 6f, weight = 0.82f, restitution = 0.08f, horizontalRetention = 0.86f)
        val b = PhysicsParticle(x + half, y - half, 6f, weight = 0.82f, restitution = 0.08f, horizontalRetention = 0.86f)
        val c = PhysicsParticle(x + half, y + half, 6f, weight = 0.82f, restitution = 0.08f, horizontalRetention = 0.86f)
        val d = PhysicsParticle(x - half, y + half, 6f, weight = 0.82f, restitution = 0.08f, horizontalRetention = 0.86f)
        val corners = listOf(a, b, c, d)
        particles.addAll(corners)

        // Four edges plus both diagonals preserve the box shape while it tumbles.
        val pairs = listOf(a to b, b to c, c to d, d to a, a to c, b to d)
        for ((first, second) in pairs) {
            constraints += DistanceConstraint(first, second, distance(first, second), 0.99f)
        }
        crates += BoxBody(corners)
    }

    fun spawnPlatform(x: Float, y: Float) {
        val halfWidth = 104f
        val left = (x - halfWidth).coerceAtLeast(0f)
        val right = (x + halfWidth).coerceAtMost(worldWidth)
        if (right - left >= 24f) platforms += Platform(left, right, y)
    }

    fun removeParticle(particle: PhysicsParticle): Boolean {
        val ragdoll = ragdolls.firstOrNull { particle in it.points }
        if (ragdoll != null) {
            val members = ragdoll.points.toSet()
            particles.removeAll(members)
            constraints.removeAll { it.a in members || it.b in members }
            ragdolls.remove(ragdoll)
            return true
        }

        val crate = crates.firstOrNull { particle in it.points }
        if (crate != null) {
            val members = crate.points.toSet()
            particles.removeAll(members)
            constraints.removeAll { it.a in members || it.b in members }
            crates.remove(crate)
            return true
        }

        if (balls.remove(particle)) {
            particles.remove(particle)
            constraints.removeAll { it.a === particle || it.b === particle }
            return true
        }
        return false
    }

    fun clear() {
        particles.clear()
        constraints.clear()
        ragdolls.clear()
        crates.clear()
        balls.clear()
        platforms.clear()
        accumulator = 0f
    }

    fun nearestParticle(x: Float, y: Float, maxDistance: Float): PhysicsParticle? {
        var best: PhysicsParticle? = null
        var bestDistanceSquared = maxDistance * maxDistance
        for (particle in particles) {
            val dx = particle.x - x
            val dy = particle.y - y
            val distanceSquared = dx * dx + dy * dy
            if (distanceSquared < bestDistanceSquared) {
                best = particle
                bestDistanceSquared = distanceSquared
            }
        }
        return best
    }

    fun step(deltaSeconds: Float, timeScale: Float = 1f) {
        val elapsed = deltaSeconds.coerceIn(0f, 0.05f) * timeScale.coerceIn(0.05f, 2f)
        accumulator = (accumulator + elapsed).coerceAtMost(0.12f)

        var steps = 0
        while (accumulator >= fixedStep && steps < 5) {
            simulate(fixedStep)
            accumulator -= fixedStep
            steps++
        }
    }

    private fun simulate(dt: Float) {
        val gravityStep = gravity * dt * dt

        for (particle in particles) {
            val velocityX = (particle.x - particle.oldX) * 0.997f
            val velocityY = (particle.y - particle.oldY) * 0.997f
            particle.oldX = particle.x
            particle.oldY = particle.y
            particle.x += velocityX
            particle.y += velocityY + gravityStep

            val minX = particle.radius
            val maxX = max(minX, worldWidth - particle.radius)
            if (particle.x < minX) {
                particle.x = minX
                particle.oldX = particle.x + velocityX * 0.12f
            } else if (particle.x > maxX) {
                particle.x = maxX
                particle.oldX = particle.x + velocityX * 0.12f
            }
        }

        repeat(solverIterations) {
            for (joint in constraints) solve(joint)
            solveBodyCollisions()
            resolveFloorAndPlatforms()
        }
    }

    private fun solve(joint: DistanceConstraint) {
        val dx = joint.b.x - joint.a.x
        val dy = joint.b.y - joint.a.y
        val length = sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
        val difference = (length - joint.length) / length * joint.stiffness
        val totalWeight = joint.a.weight + joint.b.weight
        if (totalWeight <= 0f) return

        val moveA = joint.a.weight / totalWeight
        val moveB = joint.b.weight / totalWeight
        joint.a.x += dx * difference * moveA
        joint.a.y += dy * difference * moveA
        joint.b.x -= dx * difference * moveB
        joint.b.y -= dy * difference * moveB
    }

    private fun solveBodyCollisions() {
        // Each list represents one rigid-ish object. Parts of one ragdoll do not
        // collide with each other, avoiding the jitter caused by self-collision.
        val bodies = ArrayList<List<PhysicsParticle>>(ragdolls.size + crates.size + balls.size)
        ragdolls.forEach { bodies += it.points }
        crates.forEach { bodies += it.points }
        balls.forEach { bodies += listOf(it) }

        for (i in bodies.indices) {
            for (j in i + 1 until bodies.size) {
                val first = bodies[i]
                val second = bodies[j]
                for (a in first) {
                    for (b in second) separate(a, b)
                }
            }
        }
    }

    private fun separate(a: PhysicsParticle, b: PhysicsParticle) {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val minimum = (a.radius + b.radius) * 0.86f
        val distanceSquared = dx * dx + dy * dy
        if (distanceSquared < 0.0001f || distanceSquared >= minimum * minimum) return

        val distance = sqrt(distanceSquared)
        val overlap = (minimum - distance) / distance
        val totalWeight = a.weight + b.weight
        if (totalWeight <= 0f) return

        val moveA = a.weight / totalWeight
        val moveB = b.weight / totalWeight
        a.x -= dx * overlap * moveA
        a.y -= dy * overlap * moveA
        b.x += dx * overlap * moveB
        b.y += dy * overlap * moveB
    }

    private fun resolveFloorAndPlatforms() {
        for (particle in particles) {
            if (particle.y + particle.radius > groundY) {
                val impactY = particle.y - particle.oldY
                val velocityX = particle.x - particle.oldX
                particle.y = groundY - particle.radius
                particle.oldY = particle.y + max(0f, impactY) * particle.restitution
                particle.oldX = particle.x - velocityX * particle.horizontalRetention
            }

            for (platform in platforms) {
                val wasAbove = particle.oldY + particle.radius <= platform.y + 3f
                val overlapsPlatform = particle.x + particle.radius * 0.45f >= platform.left &&
                    particle.x - particle.radius * 0.45f <= platform.right
                if (wasAbove && overlapsPlatform &&
                    particle.y + particle.radius > platform.y
                ) {
                    val impactY = particle.y - particle.oldY
                    val velocityX = particle.x - particle.oldX
                    particle.y = platform.y - particle.radius
                    particle.oldY = particle.y + max(0f, impactY) * particle.restitution
                    particle.oldX = particle.x - velocityX * particle.horizontalRetention
                }
            }
        }
    }

    private fun distance(a: PhysicsParticle, b: PhysicsParticle): Float {
        val dx = a.x - b.x
        val dy = a.y - b.y
        return sqrt(dx * dx + dy * dy)
    }
}
