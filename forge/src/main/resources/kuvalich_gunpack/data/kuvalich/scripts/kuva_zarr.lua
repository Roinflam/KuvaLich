local zarr = {}

function zarr.modify_property(api, id, current)
    if api:getFireMode() ~= BURST then return current end
    if id == "explode_enabled" then return false end
    if id == "bullet_amount" then return 10 * current end
    if id == "bullet_gravity" then return 0.015 end
    if id == "bullet_life" then return 0.4 end
    return current
end

function zarr.start_reload(api)
    api:cacheScriptData({
        nextTick = 1050,
        empty = api:getReloadStateType() == EMPTY_RELOAD_FEEDING
    })
    return true
end

function zarr.interrupt_reload(api)
    local state = api:getCachedScriptData()
    if state and not state.finish then state.finish = api:getReloadTime() + 390 end
end

function zarr.tick_reload(api)
    local state = api:getCachedScriptData()
    if not state or not state.nextTick then return NOT_RELOADING, -1 end
    local time = api:getReloadTime()
    if not state.finish then
        if api:getAmmoCountInMagazine() >= api:getMaxAmmoCount() or not api:hasAmmoToConsume() then
            state.finish = time + 390
        elseif time >= state.nextTick then
            local moved = 1
            if api:isReloadingNeedConsumeAmmo() then moved = api:consumeAmmoFromPlayer(1) end
            if moved == 1 then api:putAmmoInMagazine(1) end
            if moved == 0 or api:getAmmoCountInMagazine() >= api:getMaxAmmoCount() or not api:hasAmmoToConsume() then
                state.finish = time + 390
                -- 从空仓装满的那次多拉一下炮管上膛，和 feed_5 末尾的 0.4 秒对齐
                if state.empty and api:getAmmoCountInMagazine() >= api:getMaxAmmoCount() then
                    state.finish = state.finish + 400
                end
            else
                state.nextTick = state.nextTick + 840
            end
        end
    end
    if state.finish then
        if time >= state.finish then return NOT_RELOADING, -1 end
        local mode = state.empty and EMPTY_RELOAD_FINISHING or TACTICAL_RELOAD_FINISHING
        return mode, state.finish - time
    end
    local mode = state.empty and EMPTY_RELOAD_FEEDING or TACTICAL_RELOAD_FEEDING
    return mode, math.max(0, state.nextTick - time)
end

return zarr
