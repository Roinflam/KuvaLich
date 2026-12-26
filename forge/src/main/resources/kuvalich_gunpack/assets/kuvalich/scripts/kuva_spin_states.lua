local base = require("tacz_default_state_machine")

-- 时间常数和停火判定。两把以上的枪共用，各枪的角度、档数写在 display 的 state_machine_param 里。
local RISE = 0.12
local LATE = 100
local GRACE = 300
local NOTCH = 0.13

local spin = {}

local function slot(ctx, index)
    return ctx:getTrack(base.BLENDING_TRACK_LINE, base.blending_track_top.value + index)
end

local function hold(ctx, name, index)
    ctx:runAnimation(name, slot(ctx, index), true, LOOP, 0)
    ctx:pauseAnimation(slot(ctx, index))
    ctx:setAnimationProgress(slot(ctx, index), 0, true)
end

function spin.entry(self, ctx)
    local p = ctx:getStateMachineParams()
    self.spin = {
        turn = p and p.spin_turn or 0, step = p and p.spin_step or 0, detent = p and p.spin_detent or 30, coast = p and p.spin_coast or 0.9,
        shots = p and p.spin_shots or 0, close = p and p.spin_close or 0.6,
        deg = 0, vel = 0, count = 0, open = 0, at = ctx:getCurrentTimestamp()
    }
    if self.spin.turn > 0 or self.spin.step > 0 then hold(ctx, "spin_turn", 0) end
    if self.spin.shots > 0 then hold(ctx, "spin_open", 1) end
end

function spin.transition(self, ctx, input)
    local d = self.spin
    if input == INPUT_SHOOT then
        if d.step > 0 then
            d.goal, d.from, d.t = (d.goal or d.deg) + d.step, d.deg, 0
        end
        if ctx:getFireMode() == SEMI then return end
        local now = ctx:getCurrentTimestamp()
        if d.lapse and now > d.lapse then d.count = 0 end
        d.shot, d.slide, d.lapse = now, nil, nil
        d.count = math.min(d.shots, d.count + 1)
    elseif input == INPUT_RELOAD or input == INPUT_PUT_AWAY or input == INPUT_INSPECT then
        d.shot, d.count = nil, 0
    end
end

local function turn(d, dt, gap)
    if d.shot then
        d.vel = d.vel + (d.turn * 1000 / gap - d.vel) * math.min(1, dt / RISE)
        d.deg = d.deg + d.vel * dt
        return
    end
    local s = d.slide
    if not s then
        -- 滑到最近的整格，免得停在两格中间。
        local travel = math.ceil((d.deg + d.vel * d.coast / 3) / d.detent) * d.detent - d.deg
        s = {from = d.deg, travel = travel, time = math.min(1.5 * d.coast, 3 * travel / d.vel), t = 0}
        d.slide = s
    end
    s.t = s.t + dt
    local left = 1 - math.min(1, s.t / s.time)
    d.deg = s.from + s.travel * (1 - left ^ 3)
    d.vel = 3 * s.travel / s.time * left ^ 2
    if left <= 0 then d.deg, d.vel, d.slide = d.deg % 360, 0, nil end
end

-- 每发拨一格：冲过一点再落回格上。
local function notch(d, dt)
    d.t = d.t + dt
    local u = math.min(1, d.t / NOTCH) - 1
    d.deg = d.from + (d.goal - d.from) * (1 + 2.4 * u ^ 3 + 1.4 * u ^ 2)
    if u >= 0 then d.deg, d.goal = d.goal % 360, nil end
end

function spin.update(self, ctx)
    local d, now = self.spin, ctx:getCurrentTimestamp()
    local dt = math.max(0, math.min(100, now - d.at)) / 1000
    d.at = now
    if d.goal then
        notch(d, dt)
        ctx:setAnimationProgress(slot(ctx, 0), (d.deg % 360) / 360, true)
    end
    if not d.shot and d.vel <= 0 and d.open <= 0 then return end
    local gap = math.max(1, ctx:getShootInterval())
    -- 停火后服务端清零热量，间隔会跳回最慢一档；这里先断开，盘子才不会又转起来。
    if d.shot and now - d.shot > gap + LATE then d.shot, d.lapse = nil, d.shot + gap + GRACE end
    -- 掉帧时下一发会晚到，档数等热量真正清零再归零，灯圈才不会打到一半熄掉重来。
    if d.lapse and now > d.lapse then d.count, d.lapse = 0, nil end
    if d.turn > 0 and (d.shot or d.vel > 0) then
        turn(d, dt, gap)
        ctx:setAnimationProgress(slot(ctx, 0), (d.deg % 360) / 360, true)
    end
    if d.shots > 0 then
        local goal = d.count / d.shots
        if d.shot then
            d.open = math.max(d.open, math.min(goal, d.open + dt * 6))
        else
            d.open = math.max(0, d.open - dt / d.close)
        end
        ctx:setAnimationProgress(slot(ctx, 1), d.open * 0.999, true)
    end
end

function spin.attach(machine)
    local states, initialize = machine.states, machine.initialize
    machine.ADS_states = require("kuvalich_kuva_sight_states")
    function machine:states()
        local list = states(self)
        list[#list + 1] = spin
        return list
    end
    function machine:initialize(ctx)
        initialize(self, ctx)
        ctx:ensureTracksAmount(base.BLENDING_TRACK_LINE, base.blending_track_top.value + 2)
    end
    return machine
end

return spin
