package com.tianji.learning.controller;


import com.tianji.common.domain.dto.PageDTO;
import com.tianji.learning.domain.dto.ReplyDTO;
import com.tianji.learning.domain.query.ReplyPageQuery;
import com.tianji.learning.domain.vo.ReplyVO;
import com.tianji.learning.service.IInteractionReplyService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 互动问题的回答或评论 前端控制器
 * </p>
 *
 * @author j1f
 * @since 2026-04-12
 */
@RestController
@RequestMapping("/replies")
@Api(tags = "互动问题的回答或评论")
@RequiredArgsConstructor
public class InteractionReplyController {
    private final IInteractionReplyService interactionReplyService;
    @PostMapping
    @ApiOperation("添加回答或评论")
    public void addReply(@RequestBody ReplyDTO replyDTO) {
        interactionReplyService.addReply(replyDTO);
    }
    @GetMapping("/page")
    @ApiOperation("分页查询回答或评论")
    public PageDTO<ReplyVO> getReplyPage(ReplyPageQuery query){
        return interactionReplyService.getReplyPage(query,false);
    }
   
}
