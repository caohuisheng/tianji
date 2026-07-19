package com.tianji.learning.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.tianji.api.client.user.UserClient;
import com.tianji.api.dto.user.UserDTO;
import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.DateUtils;
import com.tianji.common.utils.UserContext;
import com.tianji.learning.constants.RedisConstants;
import com.tianji.learning.domain.po.PointsBoard;
import com.tianji.learning.domain.query.PointsBoardQuery;
import com.tianji.learning.domain.vo.PointsBoardItemVO;
import com.tianji.learning.domain.vo.PointsBoardVO;
import com.tianji.learning.mapper.PointsBoardMapper;
import com.tianji.learning.service.IPointsBoardService;
import com.tianji.learning.utils.TableInfoContext;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.BoundZSetOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * <p>
 * 学霸天梯榜 服务实现类
 * </p>
 *
 * @author caohuisheng
 * @since 2026-07-18
 */
@Service
@RequiredArgsConstructor
public class PointsBoardServiceImpl extends ServiceImpl<PointsBoardMapper, PointsBoard> implements IPointsBoardService {

    private final StringRedisTemplate redisTemplate;
    private final UserClient userClient;

    @Override
    public PointsBoardVO queryPointsBoardBySeason(PointsBoardQuery query) {
        // 1.判断是否是当前赛季
        Long season = query.getSeason();
        boolean isCurrent = season == null || season == 0;
        // 2.获取redis key
        LocalDate now = LocalDate.now();
        String key = RedisConstants.POINTS_BOARD_KEY_PREFIX + now.format(DateUtils.POINTS_BOARD_SUFFIX_FORMATTER);
        // 2.查询我的榜单排名和积分值
        PointsBoard myBoard = isCurrent ? queryMyCurrentBoard(key) : queryMyHistoryBoard(season);
        // 3.查询积分榜前100名列表
        List<PointsBoard> boardList = isCurrent ? queryCurrentBoardList(key, query.getPageNo(), query.getPageSize()) :
                queryHistoryBoardList(query);
        // 4.查询用户信息
        List<Long> uIds = boardList.stream().map(PointsBoard::getUserId).collect(Collectors.toList());
        List<UserDTO> userList = userClient.queryUserByIds(uIds);
        Map<Long, String> userMap = new HashMap<>(userList.size());
        if(CollUtils.isNotEmpty(userList)){
            userMap = userList.stream().collect(Collectors.toMap(UserDTO::getId, UserDTO::getName));
        }
        // 5.封装结果返回
        List<PointsBoardItemVO> voList = new ArrayList<>(boardList.size());
        for (PointsBoard board : boardList) {
            PointsBoardItemVO vo = new PointsBoardItemVO();
            voList.add(vo);
            vo.setName(userMap.getOrDefault(board.getUserId(), ""));
            vo.setPoints(board.getPoints());
            vo.setRank(board.getRank());
        }
        PointsBoardVO res = new PointsBoardVO();
        if(myBoard != null){
            res.setPoints(myBoard.getPoints());
            res.setRank(myBoard.getRank());
        }
        res.setBoardList(voList);
        return res;
    }

    @Override
    public void createPointsBoardTable(Integer seasonId) {
        getBaseMapper().createPointsBoardTable(PointsBoard.TABLE_NAME_PREFIX + seasonId);
    }

    private List<PointsBoard> queryHistoryBoardList(PointsBoardQuery query) {
        // 1.设置表名
        TableInfoContext.setInfo(PointsBoard.TABLE_NAME_PREFIX + query.getSeason());
        // 2.查询历史榜单列表
        Page<PointsBoard> page = lambdaQuery().page(query.toMpPage("id", true));
        List<PointsBoard> list = page.getRecords();
        list.forEach(p -> {
            p.setRank(p.getId().intValue());
        });
        return list;
    }

    @Override
    public List<PointsBoard> queryCurrentBoardList(String key, Integer pageNo, Integer pageSize) {
        // 1.计算分页参数
        int start = (pageNo - 1) * pageSize;
        int end = start + pageSize - 1;
        // 2.查询
        Set<ZSetOperations.TypedTuple<String>> tuples = redisTemplate.opsForZSet().reverseRangeWithScores(key, start, end);
        if(CollUtils.isEmpty(tuples)){
            return CollUtils.emptyList();
        }
        // 3.封装结果返回
        List<PointsBoard> res = new ArrayList<>(tuples.size());
        int rank = start + 1;
        for (ZSetOperations.TypedTuple<String> tp : tuples) {
            if(tp.getValue() == null || tp.getScore() == null){
                continue;
            }
            PointsBoard board = new PointsBoard();
            Long userId = Long.valueOf(tp.getValue());
            int points = tp.getScore().intValue();
            board.setUserId(userId);
            board.setPoints(points);
            board.setRank(rank++);
            res.add(board);
        }
        return res;
    }

    private PointsBoard queryMyHistoryBoard(Long seasonId) {
        // 1.设置表名
        TableInfoContext.setInfo(PointsBoard.TABLE_NAME_PREFIX + seasonId);
        // 2.查询我的历史榜单
        PointsBoard board = this.lambdaQuery().eq(PointsBoard::getUserId, UserContext.getUser()).one();
        if (board == null) {
            return null;
        }
        board.setRank(board.getId().intValue());
        return board;
    }

    private PointsBoard queryMyCurrentBoard(String key) {
        // 1.获取当前用户
        Long userId = UserContext.getUser();
        // 2.绑定key
        BoundZSetOperations<String, String> ops = redisTemplate.boundZSetOps(key);
        // 3.获取积分
        Double score = ops.score(userId.toString());
        // 4.获取排名
        Long rank = ops.reverseRank(userId.toString());
        // 5.封装结果返回
        PointsBoard board = new PointsBoard();
        board.setPoints(score == null ? 0 : score.intValue());
        board.setRank(rank == null ? 0 : rank.intValue() + 1);
        return board;
    }


}
