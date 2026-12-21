local drakgoon = {}

-- 原作不蓄力的散射没有穿透，蓄满的聚束穿透 1.5 米。散射档按单个目标算，聚束档沿用枪数据的穿透。
function drakgoon.modify_property(api, id, current)
    if id == "pierce" and api:getFireMode() == SEMI then return 1 end
    return current
end

return drakgoon
